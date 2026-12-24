package com.zeitler_it.nc_timetracker_android.data.repository

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.TimeZone

/**
 * The backend parses start/end with PHP's DateTime::createFromFormat
 * ("d/m/y H:i", ...) in UTC, then applies tzoffset*60 seconds itself — the
 * exact same contract the Vue frontend's manual-entry/edit-time forms use.
 */
private val API_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yy HH:mm")

private const val MILLIS_PER_MINUTE = 60_000

fun Instant.toApiDateString(): String = API_DATE_FORMATTER.withZone(ZoneId.systemDefault()).format(this)

/** Java's getRawOffset is milliseconds east of UTC; the PHP side expects
 *  JS's getTimezoneOffset() convention (minutes *west* of UTC), so negate. */
fun currentTzOffsetMinutes(): Int = tzOffsetMinutesAt(Instant.now())

/** The offset on [instant]'s date — differs from today's across a DST change (#151). */
fun Instant.tzOffsetMinutes(): Int = tzOffsetMinutesAt(this)

private fun tzOffsetMinutesAt(instant: Instant): Int = -(TimeZone.getDefault().getOffset(instant.toEpochMilli()) / MILLIS_PER_MINUTE)

/** The phone's IANA time zone; reports group rows by its days (#323). */
fun currentTimeZoneId(): String = ZoneId.systemDefault().id
