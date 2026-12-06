
package ru.nto.team

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

data class ValidatedCreateRequest(
    val fullName: String,
    val phone: String,
    val organization: String?,
    val purpose: String,
    val validFrom: LocalDateTime,
    val validTo: LocalDateTime
)

object RequestValidation {

    private val dateFormatter = DateTimeFormatter
        .ofPattern("uuuu-MM-dd'T'HH:mm:ss")
        .withResolverStyle(ResolverStyle.STRICT)

    private val dateRegex =
        Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}$")

    fun validateCreate(
        body: CreateRequestBody,
        now: LocalDateTime
    ): ValidatedCreateRequest {

        val errors = mutableMapOf<String, String>()

        val fullName = body.fullName?.trim().orEmpty()
        val phone = body.phone?.trim().orEmpty()
        val organization = body.organization
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val purpose = body.purpose?.trim().orEmpty()

        if (fullName.length !in 5..150) {
            errors["fullName"] =
                "Must contain between 5 and 150 characters"
        }

        if (!Regex("^\\+7[0-9]{10}$").matches(phone)) {
            errors["phone"] =
                "Must start with +7 and contain 10 digits after it"
        }

        if (organization != null && organization.length > 150) {
            errors["organization"] =
                "Must contain no more than 150 characters"
        }

        if (purpose.length !in 5..200) {
            errors["purpose"] =
                "Must contain between 5 and 200 characters"
        }

        fun parseDate(field: String, value: String?): LocalDateTime? {
            val text = value?.trim()

            if (text.isNullOrEmpty()) {
                errors[field] = "Required field"
                return null
            }

            if (!dateRegex.matches(text)) {
                errors[field] = "Invalid date format"
                return null
            }

            return try {
                LocalDateTime.parse(text, dateFormatter)
            } catch (e: Exception) {
                errors[field] = "Invalid date"
                null
            }
        }

        val validFrom = parseDate("validFrom", body.validFrom)
        val validTo = parseDate("validTo", body.validTo)

        if (validFrom != null && validFrom.isBefore(now)) {
            errors["validFrom"] = "Cannot be in the past"
        }

        if (validFrom != null && validTo != null) {
            if (!validTo.isAfter(validFrom)) {
                errors["validTo"] = "Must be later than validFrom"
            }

            if (validFrom.toLocalDate() != validTo.toLocalDate()) {
                errors["validTo"] =
                    "Must be on the same day as validFrom"
            }
        }

        if (errors.isNotEmpty()) {
            throw ValidationException(errors)
        }

        return ValidatedCreateRequest(
            fullName = fullName,
            phone = phone,
            organization = organization,
            purpose = purpose,
            validFrom = validFrom!!,
            validTo = validTo!!
        )
    }
}
