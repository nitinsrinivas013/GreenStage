package com.greenstage.data.repository

import com.greenstage.data.model.Community
import com.greenstage.data.model.OrganisationType

interface CommunityRepository {

    suspend fun getOwnedCommunity(): Result<Community>

    suspend fun updateCommunity(
        communityId: String,
        name: String,
        description: String,
        category: String
    ): Result<Unit>

    suspend fun updateOrganisationProfile(
        communityId: String,
        name: String,
        description: String,
        category: String,
        organisationType: OrganisationType,
        department: String,
        logoUrl: String?
    ): Result<Unit>

    suspend fun getCommunityById(communityId: String): Result<Community>

    suspend fun getAllCommunities(): Result<List<Community>>

    suspend fun followOrganisation(communityId: String): Result<Unit>

    suspend fun unfollowOrganisation(communityId: String): Result<Unit>

    suspend fun getFollowedOrganisationIds(): Result<List<String>>
}
