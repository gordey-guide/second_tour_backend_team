package ru.nto.team

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDateTime

interface StaffRepository : JpaRepository<Staff, Long> {
    fun findByCode(code: String) : Staff?
}

interface PassRequestRepository : JpaRepository<PassRequest, Long> {

    fun findAllByHost_Id(hostId: Long): List<PassRequest>

    fun findAllByHost_IdAndStatus(
        hostId: Long,
        status: RequestStatus
    ): List<PassRequest>

    fun findByIdAndHost_Id(
        id: Long,
        hostId: Long
    ): PassRequest?

    @Query("""
        SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END
        FROM PassRequest r
        WHERE r.host.id = :hostId
          AND r.phone = :phone
          AND r.status IN :statuses
          AND :newFrom < r.validTo
          AND r.validFrom < :newTo
    """)
    fun existsDuplicate(
        @Param("hostId") hostId: Long,
        @Param("phone") phone: String,
        @Param("statuses") statuses: Collection<RequestStatus>,
        @Param("newFrom") newFrom: LocalDateTime,
        @Param("newTo") newTo: LocalDateTime
    ): Boolean
}