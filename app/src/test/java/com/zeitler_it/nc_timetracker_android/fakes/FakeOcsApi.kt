package com.zeitler_it.nc_timetracker_android.fakes

import com.zeitler_it.nc_timetracker_android.data.api.OcsApi
import com.zeitler_it.nc_timetracker_android.data.api.dto.OcsBody
import com.zeitler_it.nc_timetracker_android.data.api.dto.OcsCapabilitiesDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.OcsCapabilitiesSectionsDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.OcsEnvelope
import com.zeitler_it.nc_timetracker_android.data.api.dto.OcsSelfUserDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.OcsUsersDetailsDto

class FakeOcsApi : OcsApi {
    var selfUser: OcsSelfUserDto = OcsSelfUserDto(id = "test-user")
    var usersDetails: OcsUsersDetailsDto = OcsUsersDetailsDto()
    var capabilities: OcsCapabilitiesDto = OcsCapabilitiesDto()
    var capabilitiesError: Throwable? = null

    override suspend fun getSelfUser(format: String): OcsEnvelope<OcsSelfUserDto> = OcsEnvelope(OcsBody(selfUser))

    override suspend fun getUsersDetails(format: String): OcsEnvelope<OcsUsersDetailsDto> = OcsEnvelope(OcsBody(usersDetails))

    override suspend fun getCapabilities(format: String): OcsEnvelope<OcsCapabilitiesDto> {
        capabilitiesError?.let { throw it }
        return OcsEnvelope(OcsBody(capabilities))
    }

    companion object {
        fun withTheming(
            color: String?,
            colorText: String?,
        ) = OcsCapabilitiesDto(
            OcsCapabilitiesSectionsDto(
                theming =
                    com.zeitler_it.nc_timetracker_android.data.api.dto
                        .OcsThemingDto(color, colorText),
            ),
        )
    }
}
