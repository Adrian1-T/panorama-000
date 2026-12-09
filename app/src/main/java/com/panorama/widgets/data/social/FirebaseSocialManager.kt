package com.panorama.widgets.data.social

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import com.panorama.widgets.R
import com.panorama.widgets.data.AllWidgetsState
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

object FirebaseSocialManager {

    private val auth: FirebaseAuth get() = Firebase.auth
    private val db get() = Firebase.firestore

    fun currentUid(): String? = auth.currentUser?.uid

    fun currentDisplayName(): String {
        val user = auth.currentUser ?: return "Tú"
        return user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Tú"
    }

    private val FRIEND_CODE_PREFIXES = listOf(
        "PAN",
        "CHERRY",
        "BLOSSOM",
        "SAKURA",
        "BRIOCHE",
        "CONCHA",
        "BOLLO",
        "MOCHI",
        "PETAL",
        "CROISSANT"
    )

    private const val FRIEND_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun buildFriendCode(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray())
        val prefix = FRIEND_CODE_PREFIXES[(digest[0].toInt() and 0xFF) % FRIEND_CODE_PREFIXES.size]
        val code = buildString {
            for (i in 1..5) {
                val b = digest[i].toInt() and 0xFF
                append(FRIEND_CODE_ALPHABET[b % FRIEND_CODE_ALPHABET.length])
            }
        }
        return "$prefix-$code"
    }

    suspend fun rerollFriendCode(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val currentUser = auth.currentUser ?: error("Inicia sesión con Google primero")
            val me = ensureUserProfile(currentUser)
            val currentPrefix = me.friendCode.substringBefore("-")
            val candidates = FRIEND_CODE_PREFIXES.filter { it != currentPrefix }.ifEmpty { FRIEND_CODE_PREFIXES }
            val nextPrefix = candidates.random()
            val suffix = buildString {
                repeat(5) { append(FRIEND_CODE_ALPHABET.random()) }
            }
            val newCode = "$nextPrefix-$suffix"
            db.collection("users").document(me.uid)
                .update(
                    mapOf(
                        "friendCode" to newCode,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            newCode
        }
    }

    suspend fun signInWithGoogle(activityContext: Context): Result<UserProfile> = runCatching {
        val webClientId = activityContext.getString(R.string.default_web_client_id)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credentialManager = CredentialManager.create(activityContext)
        val result = credentialManager.getCredential(activityContext, request)
        val googleCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
        val firebaseCred = GoogleAuthProvider.getCredential(googleCredential.idToken, null)
        val authResult = auth.signInWithCredential(firebaseCred).await()
        val firebaseUser = authResult.user ?: error("No se pudo iniciar sesión")
        ensureUserProfile(firebaseUser)
    }

    suspend fun signOut(context: Context) {
        auth.signOut()
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }

    suspend fun ensureUserProfile(user: FirebaseUser): UserProfile {
        val ref = db.collection("users").document(user.uid)
        val snap = ref.get().await()
        val existingCode = snap.getString("friendCode")?.takeIf { it.isNotBlank() }
        val friendCode = existingCode ?: buildFriendCode(user.uid)
        val displayName = (user.displayName ?: snap.getString("displayName"))
            ?.takeIf { it.isNotBlank() }
            ?: (user.email?.substringBefore("@") ?: "Usuario")
        val email = (user.email ?: snap.getString("email") ?: "").trim().lowercase()
        val photoUrl = user.photoUrl?.toString().orEmpty()

        val data = hashMapOf(
            "uid" to user.uid,
            "displayName" to displayName,
            "email" to email,
            "friendCode" to friendCode,
            "photoUrl" to photoUrl,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ref.set(data, SetOptions.merge()).await()
        return UserProfile(
            uid = user.uid,
            displayName = displayName,
            email = email,
            friendCode = friendCode,
            photoUrl = photoUrl
        )
    }

    fun observeSocialState(): Flow<SocialUiState> = callbackFlow {
        var profileReg: ListenerRegistration? = null
        var requestsReg: ListenerRegistration? = null
        var invitesReg: ListenerRegistration? = null
        var sharedReg: ListenerRegistration? = null

        var currentProfile: UserProfile? = null
        var currentRequests: List<FriendRequestDoc> = emptyList()
        var currentInvites: List<SharedWidgetInviteDoc> = emptyList()
        var currentShared: List<SharedWidgetDoc> = emptyList()

        fun emitCombined() {
            val user = auth.currentUser
            if (user == null) {
                trySend(SocialUiState(isSignedIn = false))
                return
            }
            val uid = user.uid
            val fallbackProfile = currentProfile ?: UserProfile(
                uid = uid,
                displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Usuario",
                email = user.email.orEmpty().lowercase(),
                friendCode = buildFriendCode(uid),
                photoUrl = user.photoUrl?.toString().orEmpty()
            )
            val friends = currentRequests
                .filter { it.status == "accepted" }
                .map {
                    FriendSummary(
                        uid = it.otherUid(uid),
                        displayName = it.otherName(uid).ifBlank { "Amigo" },
                        friendCode = it.otherCode(uid)
                    )
                }
                .distinctBy { it.uid }
            val incoming = currentRequests.filter { it.status == "pending" && it.toUid == uid }
            val outgoing = currentRequests.filter { it.status == "pending" && it.fromUid == uid }

            trySend(
                SocialUiState(
                    isSignedIn = true,
                    profile = fallbackProfile,
                    friends = friends,
                    incomingFriendRequests = incoming,
                    outgoingFriendRequests = outgoing,
                    pendingWidgetInvites = currentInvites.filter { it.status == "pending" },
                    sharedWidgets = currentShared
                )
            )
        }

        fun detachFirestore() {
            profileReg?.remove(); profileReg = null
            requestsReg?.remove(); requestsReg = null
            invitesReg?.remove(); invitesReg = null
            sharedReg?.remove(); sharedReg = null
            currentProfile = null
            currentRequests = emptyList()
            currentInvites = emptyList()
            currentShared = emptyList()
        }

        fun attachForUser(user: FirebaseUser) {
            val uid = user.uid
            profileReg = db.collection("users").document(uid)
                .addSnapshotListener { snap, _ ->
                    if (snap != null && snap.exists()) {
                        currentProfile = UserProfile(
                            uid = uid,
                            displayName = snap.getString("displayName") ?: "Usuario",
                            email = snap.getString("email") ?: "",
                            friendCode = snap.getString("friendCode") ?: buildFriendCode(uid),
                            photoUrl = snap.getString("photoUrl") ?: ""
                        )
                        emitCombined()
                    }
                }

            requestsReg = db.collection("friend_requests")
                .whereArrayContains("pairIds", uid)
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        currentRequests = snap.documents.mapNotNull { doc -> parseFriendRequest(doc) }
                        emitCombined()
                    }
                }

            invitesReg = db.collection("shared_widget_invites")
                .whereEqualTo("toUid", uid)
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        currentInvites = snap.documents.mapNotNull { doc -> parseWidgetInvite(doc) }
                        emitCombined()
                    }
                }

            sharedReg = db.collection("shared_widgets")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        currentShared = snap.documents.mapNotNull { doc -> parseSharedWidget(doc) }
                        emitCombined()
                    }
                }
        }

        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            detachFirestore()
            val user = firebaseAuth.currentUser
            if (user == null) {
                trySend(SocialUiState(isSignedIn = false))
            } else {
                emitCombined()
                attachForUser(user)
            }
        }

        auth.addAuthStateListener(authListener)
        awaitClose {
            auth.removeAuthStateListener(authListener)
            detachFirestore()
        }
    }

    suspend fun sendFriendRequest(rawInput: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val currentUser = auth.currentUser ?: error("Inicia sesión con Google primero")
            val me = ensureUserProfile(currentUser)
            val cleaned = rawInput.trim()
            if (cleaned.isBlank()) error("Escribe un código o correo")

            val targetSnap = if (cleaned.contains("@")) {
                db.collection("users")
                    .whereEqualTo("email", cleaned.lowercase())
                    .limit(1)
                    .get()
                    .await()
            } else {
                val upper = cleaned.uppercase()
                val normalizedCode = if ("-" in upper) upper else "PAN-$upper"
                db.collection("users")
                    .whereEqualTo("friendCode", normalizedCode)
                    .limit(1)
                    .get()
                    .await()
            }

            val targetDoc = targetSnap.documents.firstOrNull()
                ?: error("No se encontró ninguna persona con ese dato")
            val targetUid = targetDoc.getString("uid") ?: targetDoc.id
            if (targetUid == me.uid) error("No puedes agregarte a ti mismo")

            val targetName = targetDoc.getString("displayName") ?: "Amigo"
            val targetCode = targetDoc.getString("friendCode") ?: buildFriendCode(targetUid)

            val sortedPair = listOf(me.uid, targetUid).sorted()
            val reqId = "${sortedPair[0]}_${sortedPair[1]}"
            val reqRef = db.collection("friend_requests").document(reqId)
            val existing = reqRef.get().await()
            if (existing.exists()) {
                val st = existing.getString("status")
                if (st == "accepted") error("Ya son amigos")
                if (st == "pending") error("Ya existe una solicitud pendiente")
            }

            val payload = hashMapOf(
                "pairIds" to sortedPair,
                "fromUid" to me.uid,
                "fromName" to me.displayName,
                "fromCode" to me.friendCode,
                "toUid" to targetUid,
                "toName" to targetName,
                "toCode" to targetCode,
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            reqRef.set(payload).await()
            "Solicitud enviada a $targetName"
        }
    }

    suspend fun respondToFriendRequest(requestId: String, accept: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                db.collection("friend_requests").document(requestId)
                    .update(
                        mapOf(
                            "status" to if (accept) "accepted" else "declined",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
                Unit
            }
        }

    suspend fun createSharedWidget(
        type: WidgetType,
        state: AllWidgetsState,
        friends: List<FriendSummary>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val currentUser = auth.currentUser ?: error("Inicia sesión con Google primero")
            val me = ensureUserProfile(currentUser)
            val invited = friends.map { it.uid }.distinct().filter { it != me.uid }
            if (invited.isEmpty()) error("Elige al menos 1 amigo")

            val sharedRef = db.collection("shared_widgets").document()
            val sharedId = sharedRef.id
            val title = SharedPayloadCodec.displayTitle(type, state)
            val payloadJson = SharedPayloadCodec.encodeFromState(
                type = type,
                state = state,
                actorUid = me.uid,
                actorName = me.displayName
            )

            val docData = hashMapOf(
                "sharedId" to sharedId,
                "ownerUid" to me.uid,
                "widgetType" to type.id,
                "title" to title,
                "memberUids" to listOf(me.uid),
                "invitedUids" to invited,
                "memberNames" to mapOf(me.uid to me.displayName),
                "payloadJson" to payloadJson,
                "updatedByUid" to me.uid,
                "updatedByName" to me.displayName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            sharedRef.set(docData).await()

            invited.forEach { friendUid ->
                val inviteId = "${sharedId}_${friendUid}"
                val inviteData = hashMapOf(
                    "sharedId" to sharedId,
                    "widgetType" to type.id,
                    "widgetTitle" to title,
                    "fromUid" to me.uid,
                    "fromName" to me.displayName,
                    "toUid" to friendUid,
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("shared_widget_invites").document(inviteId).set(inviteData).await()
            }
            sharedId
        }
    }

    suspend fun inviteMoreFriends(
        sharedId: String,
        type: WidgetType,
        widgetTitle: String,
        friends: List<FriendSummary>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val currentUser = auth.currentUser ?: error("Inicia sesión con Google primero")
            val me = ensureUserProfile(currentUser)
            val targetUids = friends.map { it.uid }.distinct().filter { it != me.uid }
            if (targetUids.isEmpty()) return@runCatching

            db.collection("shared_widgets").document(sharedId)
                .update("invitedUids", FieldValue.arrayUnion(*targetUids.toTypedArray()))
                .await()

            targetUids.forEach { friendUid ->
                val inviteId = "${sharedId}_${friendUid}"
                val inviteData = hashMapOf(
                    "sharedId" to sharedId,
                    "widgetType" to type.id,
                    "widgetTitle" to widgetTitle,
                    "fromUid" to me.uid,
                    "fromName" to me.displayName,
                    "toUid" to friendUid,
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("shared_widget_invites").document(inviteId).set(inviteData).await()
            }
        }
    }

    suspend fun respondToWidgetInvite(
        invite: SharedWidgetInviteDoc,
        accept: Boolean
    ): Result<SharedWidgetDoc?> = withContext(Dispatchers.IO) {
        runCatching {
            val currentUser = auth.currentUser ?: error("Inicia sesión con Google primero")
            val me = ensureUserProfile(currentUser)

            if (accept) {
                db.collection("shared_widgets").document(invite.sharedId)
                    .update(
                        mapOf(
                            "memberUids" to FieldValue.arrayUnion(me.uid),
                            "invitedUids" to FieldValue.arrayRemove(me.uid),
                            "memberNames.${me.uid}" to me.displayName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            }

            db.collection("shared_widget_invites").document(invite.id)
                .update(
                    mapOf(
                        "status" to if (accept) "accepted" else "declined",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()

            if (accept) {
                val snap = db.collection("shared_widgets").document(invite.sharedId).get().await()
                parseSharedWidget(snap)
            } else {
                null
            }
        }
    }

    suspend fun pushSharedPayload(
        sharedId: String,
        type: WidgetType,
        state: AllWidgetsState
    ) {
        if (sharedId.isBlank() || !type.isShareable) return
        val currentUser = auth.currentUser ?: return
        val name = currentUser.displayName
            ?.takeIf { it.isNotBlank() }
            ?: (currentUser.email?.substringBefore("@") ?: "Usuario")
        val title = SharedPayloadCodec.displayTitle(type, state)

        withContext(Dispatchers.IO) {
            runCatching {
                val docRef = db.collection("shared_widgets").document(sharedId)
                if (type == WidgetType.GROUP_MOOD ||
                    type == WidgetType.GROUP_NOTE ||
                    type == WidgetType.GROUP_GOAL ||
                    type == WidgetType.SLEEP ||
                    type == WidgetType.MEMORY_GALLERY ||
                    type == WidgetType.GROUP_PING ||
                    type == WidgetType.GROUP_QUESTION
                ) {
                    db.runTransaction { tx ->
                        val snap = tx.get(docRef)
                        val existingJson = snap.getString("payloadJson") ?: "{}"
                        val mergedJson = SharedPayloadCodec.mergeForConcurrentPush(
                            type = type,
                            existingPayloadJson = existingJson,
                            incomingState = state,
                            actorUid = currentUser.uid,
                            actorName = name
                        )
                        tx.update(
                            docRef,
                            mapOf(
                                "title" to title,
                                "payloadJson" to mergedJson,
                                "updatedByUid" to currentUser.uid,
                                "updatedByName" to name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }.await()
                } else {
                    val payloadJson = SharedPayloadCodec.encodeFromState(type, state, currentUser.uid, name)
                    docRef.update(
                        mapOf(
                            "title" to title,
                            "payloadJson" to payloadJson,
                            "updatedByUid" to currentUser.uid,
                            "updatedByName" to name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }
    }

    suspend fun updateMyMoodInGroupDoc(
        doc: SharedWidgetDoc,
        moodId: String,
        statusText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val currentUser = auth.currentUser ?: error("Inicia sesión primero")
            val name = currentDisplayName()
            val decoded = SharedPayloadCodec.decodeGroupMood(doc, currentUser.uid)
            val updated = decoded.copy(myMoodId = moodId, myStatusText = statusText)
            val docRef = db.collection("shared_widgets").document(doc.sharedId)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val existingJson = snap.getString("payloadJson") ?: doc.payloadJson
                val mergedJson = SharedPayloadCodec.mergeForConcurrentPush(
                    type = WidgetType.GROUP_MOOD,
                    existingPayloadJson = existingJson,
                    incomingState = AllWidgetsState(groupMood = updated),
                    actorUid = currentUser.uid,
                    actorName = name
                )
                tx.update(
                    docRef,
                    mapOf(
                        "payloadJson" to mergedJson,
                        "updatedByUid" to currentUser.uid,
                        "updatedByName" to name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Unit
        }
    }

    suspend fun pullAllSharedWidgetsOnce(context: Context) {
        val uid = auth.currentUser?.uid ?: return
        withContext(Dispatchers.IO) {
            runCatching {
                val snap = db.collection("shared_widgets")
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
                val docs = snap.documents.mapNotNull { parseSharedWidget(it) }
                if (docs.isNotEmpty()) {
                    WidgetsRepository(context.applicationContext).applySharedDocsFromCloud(docs)
                }
            }
        }
    }

    private fun parseFriendRequest(doc: DocumentSnapshot): FriendRequestDoc? {
        if (!doc.exists()) return null
        val pairRaw = doc.get("pairIds") as? List<*> ?: emptyList<Any>()
        return FriendRequestDoc(
            id = doc.id,
            pairIds = pairRaw.mapNotNull { it as? String },
            fromUid = doc.getString("fromUid") ?: "",
            fromName = doc.getString("fromName") ?: "",
            fromCode = doc.getString("fromCode") ?: "",
            toUid = doc.getString("toUid") ?: "",
            toName = doc.getString("toName") ?: "",
            toCode = doc.getString("toCode") ?: "",
            status = doc.getString("status") ?: "pending"
        )
    }

    private fun parseWidgetInvite(doc: DocumentSnapshot): SharedWidgetInviteDoc? {
        if (!doc.exists()) return null
        return SharedWidgetInviteDoc(
            id = doc.id,
            sharedId = doc.getString("sharedId") ?: "",
            widgetType = doc.getString("widgetType") ?: "",
            widgetTitle = doc.getString("widgetTitle") ?: "",
            fromUid = doc.getString("fromUid") ?: "",
            fromName = doc.getString("fromName") ?: "",
            toUid = doc.getString("toUid") ?: "",
            status = doc.getString("status") ?: "pending"
        )
    }

    private fun parseSharedWidget(doc: DocumentSnapshot): SharedWidgetDoc? {
        if (!doc.exists()) return null
        val membersRaw = doc.get("memberUids") as? List<*> ?: emptyList<Any>()
        val invitedRaw = doc.get("invitedUids") as? List<*> ?: emptyList<Any>()
        val namesRaw = doc.get("memberNames") as? Map<*, *> ?: emptyMap<Any, Any>()
        val memberNames = namesRaw.entries.mapNotNull { (k, v) ->
            val key = k as? String
            val value = v as? String
            if (key != null && value != null) key to value else null
        }.toMap()
        return SharedWidgetDoc(
            sharedId = doc.getString("sharedId") ?: doc.id,
            ownerUid = doc.getString("ownerUid") ?: "",
            widgetType = doc.getString("widgetType") ?: "",
            title = doc.getString("title") ?: "",
            memberUids = membersRaw.mapNotNull { it as? String },
            invitedUids = invitedRaw.mapNotNull { it as? String },
            memberNames = memberNames,
            payloadJson = doc.getString("payloadJson") ?: "{}",
            updatedByUid = doc.getString("updatedByUid") ?: "",
            updatedByName = doc.getString("updatedByName") ?: ""
        )
    }
}
