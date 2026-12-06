package ru.nto.team

import jakarta.persistence.*

@Entity
@Table(name = "staff")
class Staff(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null,

    @Column(name = "code", nullable = false, unique = true)
    var code: String = "",

    @Column(name = "full_name", nullable = false)
    var fullName: String = "",
)