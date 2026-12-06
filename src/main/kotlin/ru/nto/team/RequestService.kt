package ru.nto.team

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

@Service
class RequestService(
    private val staffRepository: StaffRepository,
    private val passRequestRepository: PassRequestRepository,
    private val clock: Clock
) {

    companion object {
        private val DATE_FORMATTER =
            DateTimeFormatter
                .ofPattern("uuuu-MM-dd'T'HH:mm:ss")
                .withResolverStyle(ResolverStyle.STRICT)

        private val DATE_REGEX =
            Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}$")
    }

    private fun getStaff(code: String): Staff {
        if (!Regex("^[A-Za-z0-9]{4}$").matches(code)) {
            throw ApiException(400, "Invalid code format")
        }

        return staffRepository.findByCode(code)
            ?: throw ApiException(401, "Unauthorized")
    }

    private fun getRequest(id: Long): PassRequest {
        return passRequestRepository.findById(id).orElse(null)
            ?: throw ApiException(404, "Request not found")
    }

    private fun toDetails(request: PassRequest): RequestDetailsDto {
        return RequestDetailsDto(
            id = request.id!!,
            fullName = request.fullName,
            phone = request.phone,
            organization = request.organization,
            purpose = request.purpose,
            validFrom = request.validFrom,
            validTo = request.validTo,
            status = request.status,
            comment = request.comment,
            createdAt = request.createdAt,
            updatedAt = request.updatedAt
        )
    }

    fun list(code: String, status: String?): List<RequestListDto> {
        val staff = getStaff(code)

        val requests = if (status == null) {
            passRequestRepository.findAllByHost_Id(staff.id!!)
        } else {
            val parsedStatus = try {
                RequestStatus.valueOf(status)
            } catch (e: IllegalArgumentException) {
                throw ApiException(400, "Invalid status")
            }

            passRequestRepository.findAllByHost_IdAndStatus(
                staff.id!!,
                parsedStatus
            )
        }

        return requests
            .sortedWith(compareBy<PassRequest> { it.validFrom }.thenBy { it.id })
            .map {
                RequestListDto(
                    id = it.id!!,
                    fullName = it.fullName,
                    validFrom = it.validFrom,
                    validTo = it.validTo,
                    status = it.status
                )
            }
    }

    fun details(code: String, id: Long): RequestDetailsDto {
        val staff = getStaff(code)

        val request = passRequestRepository
            .findByIdAndHost_Id(id, staff.id!!)
            ?: throw ApiException(404, "Request not found")

        return toDetails(request)
    }


    @Transactional
    fun create(code: String, body: CreateRequestBody): RequestDetailsDto {
        val staff = getStaff(code)

        val now = LocalDateTime.now(clock)

        val data = RequestValidation.validateCreate(body, now)

        val duplicate = passRequestRepository.existsDuplicate(
            hostId = staff.id!!,
            phone = data.phone,
            statuses = setOf(
                RequestStatus.PENDING,
                RequestStatus.APPROVED
            ),
            newFrom = data.validFrom,
            newTo = data.validTo
        )

        if (duplicate) {
            throw ApiException(409, "Duplicate request")
        }

        val timestamp = now.withNano(0)

        val request = PassRequest(
            host = staff,
            fullName = data.fullName,
            phone = data.phone,
            organization = data.organization,
            purpose = data.purpose,
            validFrom = data.validFrom,
            validTo = data.validTo,
            status = RequestStatus.PENDING,
            comment = null,
            createdAt = timestamp,
            updatedAt = timestamp
        )

        return toDetails(passRequestRepository.save(request))
    }


    @Transactional
    fun cancel(code: String, id: Long): RequestDetailsDto {
        val staff = getStaff(code)

        val request = passRequestRepository
            .findByIdAndHost_Id(id, staff.id!!)
            ?: throw ApiException(404, "Request not found")

        if (request.status != RequestStatus.PENDING) {
            throw ApiException(409, "Invalid status transition")
        }

        request.status = RequestStatus.CANCELLED
        request.updatedAt = LocalDateTime.now(clock).withNano(0)

        return toDetails(passRequestRepository.save(request))
    }

    @Transactional
    fun decide(id: Long, body: DecisionBody): RequestDetailsDto {
        val request = getRequest(id)

        val targetStatus = body.status?.trim()
        val comment = body.comment?.trim()

        if (targetStatus != "APPROVED" && targetStatus != "REJECTED") {
            throw ValidationException(
                mapOf("status" to "Must be APPROVED or REJECTED")
            )
        }

        if (targetStatus == "REJECTED" &&
            (comment.isNullOrEmpty() || comment.length > 500)
        ) {
            throw ValidationException(
                mapOf("comment" to "Required for rejection; maximum 500 characters")
            )
        }

        if (request.status != RequestStatus.PENDING) {
            throw ApiException(409, "Invalid status transition")
        }

        request.status = RequestStatus.valueOf(targetStatus)
        request.comment = if (targetStatus == "REJECTED") comment else null
        request.updatedAt = LocalDateTime.now(clock).withNano(0)

        return toDetails(passRequestRepository.save(request))
    }
}