package com.greenstage.data.source.mock

import com.greenstage.data.model.AccountType
import com.greenstage.data.model.Community
import com.greenstage.data.model.OrganisationType
import com.greenstage.data.repository.AuthState
import com.greenstage.data.repository.CommunityRepository

internal class MockCommunityRepository(
    private val dataSource: MockDataSource
) : CommunityRepository {

    override suspend fun getOwnedCommunity() = runCatching {
        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId
                ?: error("No authenticated user.")

            val user = dataSource.users[userId]
                ?: error("User profile not found.")

            check(user.accountType == AccountType.ADMIN) {
                "Only administrators can access their community."
            }

            val community = dataSource.communities[userId]
                ?: error("Owned community not found.")

            check(community.createdBy == userId) {
                "You do not own this community."
            }

            community
        }
    }

    override suspend fun updateCommunity(
        communityId: String,
        name: String,
        description: String,
        category: String
    ) = runCatching {
        require(name.isNotBlank()) { "Community name cannot be empty." }
        require(description.isNotBlank()) { "Community description cannot be empty." }
        require(category.isNotBlank()) { "Community category cannot be empty." }

        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId
                ?: error("No authenticated user.")

            val user = dataSource.users[userId]
                ?: error("User profile not found.")

            check(user.accountType == AccountType.ADMIN) {
                "Only administrators can update communities."
            }

            val community = dataSource.communities[communityId]
                ?: error("Community not found.")

            check(community.createdBy == userId) {
                "You do not own this community."
            }

            val updatedCommunity = community.copy(
                name = name.trim(),
                description = description.trim(),
                category = category.trim(),
                updatedAt = System.currentTimeMillis()
            )

            dataSource.communities[communityId] = updatedCommunity
        }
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

        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId ?: error("No authenticated user.")
            val community = dataSource.communities[communityId] ?: error("Organisation not found.")
            check(community.createdBy == userId) { "You do not own this organisation." }

            dataSource.communities[communityId] = community.copy(
                name = name.trim(),
                description = description.trim(),
                category = category.trim(),
                organisationType = organisationType,
                department = department.trim(),
                logoUrl = logoUrl?.takeIf { it.isNotBlank() },
                updatedAt = System.currentTimeMillis()
            )
        }
    }

    override suspend fun getCommunityById(communityId: String): Result<Community> = runCatching {
        synchronized(dataSource.lock) {
            dataSource.currentUserId ?: error("No authenticated user.")
            dataSource.communities[communityId] ?: error("Organisation not found.")
        }
    }

    override suspend fun getAllCommunities(): Result<List<Community>> = runCatching {
        synchronized(dataSource.lock) {
            dataSource.currentUserId ?: error("No authenticated user.")
            dataSource.communities.values.sortedByDescending { it.isVerified }
        }
    }

    override suspend fun followOrganisation(communityId: String): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[userId] ?: error("User not found.")
            val community = dataSource.communities[communityId] ?: error("Organisation not found.")
            if (communityId !in user.followedOrganisationIds) {
                val updatedUser = user.copy(
                    followedOrganisationIds = user.followedOrganisationIds + communityId,
                    updatedAt = System.currentTimeMillis()
                )
                dataSource.users[userId] = updatedUser
                dataSource.communities[communityId] = community.copy(followerCount = community.followerCount + 1)
                dataSource.authState.value = AuthState.Authenticated(updatedUser)
            }
        }
    }

    override suspend fun unfollowOrganisation(communityId: String): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[userId] ?: error("User not found.")
            val community = dataSource.communities[communityId] ?: error("Organisation not found.")
            if (communityId in user.followedOrganisationIds) {
                val updatedUser = user.copy(
                    followedOrganisationIds = user.followedOrganisationIds.filterNot { it == communityId },
                    updatedAt = System.currentTimeMillis()
                )
                dataSource.users[userId] = updatedUser
                dataSource.communities[communityId] = community.copy(
                    followerCount = maxOf(0L, community.followerCount - 1)
                )
                dataSource.authState.value = AuthState.Authenticated(updatedUser)
            }
        }
    }

    override suspend fun getFollowedOrganisationIds(): Result<List<String>> = runCatching {
        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId ?: error("No authenticated user.")
            dataSource.users[userId]?.followedOrganisationIds ?: emptyList()
        }
    }
}
