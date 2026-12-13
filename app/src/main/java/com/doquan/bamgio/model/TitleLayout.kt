package com.doquan.bamgio.model

private const val SPACE = "\u00A0" // không ngắt dòng, không bị gộp như dấu cách thường

/**
 * Dòng chữ có [left] ở đầu và đồng hồ [time] ở gần mép phải của bề ngang [width]: đệm khoảng
 * trắng ở giữa theo bề rộng đo bằng [measure]. Đo với mọi chữ số là "0" để đồng hồ đứng yên khi
 * đổi giây. Không đủ chỗ thì nối bằng " · ".
 */
fun spreadTitle(left: String, time: String, width: Float, measure: (String) -> Float): String {
    val widest = time.map { if (it.isDigit()) '0' else it }.joinToString("")
    val space = measure(SPACE)
    val free = width - measure(left) - measure(widest)
    if (space <= 0f || free < space * 2) return "$left · $time"
    return left + SPACE.repeat((free / space).toInt()) + time
}
