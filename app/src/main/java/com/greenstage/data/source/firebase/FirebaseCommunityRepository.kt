package com.greenstage.data.source.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.greenstage.data.model.Community
import com.greenstage.data.model.OrganisationType
import com.greenstage.data.repository.CommunityRepository
import com.greenstage.data.source.firebase.FirestoreMapper.toCommunity
import com.greenstage.data.source.firebase.FirestoreMapper.toTimestamp
import com.greenstage.data.source.firebase.FirestoreMapper.toUser
import kotlinx.coroutines.tasks.await

class FirebaseCommunityRepository(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : CommunityRepository {

    private fun currentUid(): String {
        return firebaseAuth.currentUser?.uid
            ?: FirebaseAuth.getInstance().currentUser?.uid
            ?: error("No authenticated user.")
    }

    override suspend fun getOwnedCommunity(): Result<Community> = runCatching {
        val uid = currentUid()
        val snapshot = firestore.collection("communities").document(uid).get().await()
        val community = snapshot.toCommunity(uid) ?: error("Owned community not found.")
        check(community.createdBy == uid) { "Community owner mismatch." }
        community
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun updateCommunity(
        communityId: String,
        name: String,
        description: String,
        category: String
    ): Result<Unit> = runCatching {
        require(name.isNotBlank()) { "Community name cannot be empty." }
        require(description.isNotBlank()) { "Community description cannot be empty." }
        require(category.isNotBlank()) { "Community category cannot be empty." }

        val uid = currentUid()
        check(communityId == uid) { "You can only update your owned community." }

        val docRef = firestore.collection("communities").document(uid)
        val snapshot = docRef.get().await()
        val community = snapshot.toCommunity(uid) ?: error("Community not found.")
        check(community.createdBy == uid) { "You do not own this community." }

        val updates = mapOf(
            "name" to name.trim(),
            "description" to description.trim(),
            "category" to category.trim(),
            "updatedAt" to System.currentTimeMillis().toTimestamp()
        )
        docRef.update(updates).await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun updateOrganisationProfile(
        communityId: String,
        name: String,
        description: String,
        category: String,
        organisationType: OrganisationType,
        department: String,
        logoUrl: String?
    ): Result<Unit> = runCatching {
        require(name.isNotBlank()) { "Organisation name cannot be empty." }
        require(description.isNotBlank()) { "Description cannot be empty." }

        val uid = currentUid()
        check(communityId == uid) { "You can only update your owned organisation." }

        val updates = mapOf(
            "name" to name.trim(),
            "description" to description.trim(),
            "category" to category.trim(),
            "organisationType" to organisationType.name,
            "department" to department.trim(),
            "logoUrl" to logoUrl?.takeIf { it.isNotBlank() },
            "updatedAt" to System.currentTimeMillis().toTimestamp()
        )
        firestore.collection("communities").document(uid).update(updates).await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getCommunityById(communityId: String): Result<Community> = runCatching {
        currentUid()
        val doc = firestore.collection("communities").document(communityId).get().await()
        doc.toCommunity(communityId) ?: error("Organisation not found.")
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getAllCommunities(): Result<List<Community>> = runCatching {
        currentUid()
        val snapshot = firestore.collection("communities").get().await()
        snapshot.documents.mapNotNull { it.toCommunity(it.id) }
            .sortedByDescending { it.isVerified }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun followOrganisation(communityId: String): Result<Unit> = runCatching {
        val uid = currentUid()
        val userRef = firestore.collection("users").document(uid)
        val commRef = firestore.collection("communities").document(communityId)
        firestore.runTransaction { tx ->
            val userDoc = tx.get(userRef)
            val user = userDoc.toUser(uid) ?: error("User profile not found.")
            if (communityId !in user.followedOrganisationIds) {
                tx.update(
                    userRef,
                    mapOf(
                        "followedOrganisationIds" to FieldValue.arrayUnion(communityId),
                        "updatedAt" to System.currentTimeMillis().toTimestamp()
                    )
                )
                tx.update(commRef, "followerCount", FieldValue.increment(1))
            }
        }.await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun unfollowOrganisation(communityId: String): Result<Unit> = runCatching {
        val uid = currentUid()
        val userRef = firestore.collection("users").document(uid)
        val commRef = firestore.collection("communities").document(communityId)
        firestore.runTransaction { tx ->
            val userDoc = tx.get(userRef)
            val user = userDoc.toUser(uid) ?: error("User profile not found.")
            if (communityId in user.followedOrganisationIds) {
                tx.update(
                    userRef,
                    mapOf(
                        "followedOrganisationIds" to FieldValue.arrayRemove(communityId),
                        "updatedAt" to System.currentTimeMillis().toTimestamp()
                    )
                )
                tx.update(commRef, "followerCount", FieldValue.increment(-1))
            }
        }.await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getFollowedOrganisationIds(): Result<List<String>> = runCatching {
        val uid = currentUid()
        val doc = firestore.collection("users").document(uid).get().await()
        doc.toUser(uid)?.followedOrganisationIds ?: emptyList()
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }
}
