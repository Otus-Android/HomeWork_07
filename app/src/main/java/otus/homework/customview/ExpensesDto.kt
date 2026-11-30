package otus.homework.customview

import kotlinx.serialization.Serializable

@Serializable
data class ExpensesDto(
    val id: Int,
    val name: String,
    val amount: Int,
    val category: String,
    val time: Long
)