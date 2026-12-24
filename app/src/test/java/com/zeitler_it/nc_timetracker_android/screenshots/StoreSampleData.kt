package com.zeitler_it.nc_timetracker_android.screenshots

import com.zeitler_it.nc_timetracker_android.data.api.dto.ClientDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.ClientsResponse
import com.zeitler_it.nc_timetracker_android.data.api.dto.DayGroupDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.GoalDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.GoalsResponse
import com.zeitler_it.nc_timetracker_android.data.api.dto.ProjectDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.ProjectsResponse
import com.zeitler_it.nc_timetracker_android.data.api.dto.ReportItemDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.ReportResponse
import com.zeitler_it.nc_timetracker_android.data.api.dto.RunningIntervalDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.TagDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.TagsResponse
import com.zeitler_it.nc_timetracker_android.data.api.dto.WorkIntervalItemDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.WorkIntervalsResponse
import com.zeitler_it.nc_timetracker_android.fakes.FakeTimeTrackerApi
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private const val MINUTE = 60L
private const val HOUR = 60 * MINUTE
private const val RUNNING_SINCE = 52 * MINUTE

/**
 * Made-up but realistic data for the store screenshots, in English or
 * German. Times are relative to now, because the Timer, Dashboard and
 * Reports screens load the last days up to now.
 */
@Suppress("MagicNumber", "LongMethod") // sample data, one row per line
class StoreSampleData(
    private val german: Boolean,
) {
    private fun t(
        en: String,
        de: String,
    ) = if (german) de else en

    private val locale = if (german) Locale.GERMANY else Locale.US
    private val now = Instant.now().epochSecond

    private val acme = ClientDto(1, "Acme GmbH")
    private val northwind = ClientDto(2, "Northwind")

    private val website = ProjectDto(1, t("Website relaunch", "Website-Relaunch"), "#0082C9", clientId = 1)
    private val app = ProjectDto(2, t("Mobile app", "Mobile App"), "#E9322D", clientId = 1)
    private val support = ProjectDto(3, "Support", "#46BA61", clientId = 2)
    private val internal = ProjectDto(4, t("Internal", "Intern"), "#F0A30A")

    private val review = TagDto(1, "Review")
    private val meeting = TagDto(2, t("Meeting", "Besprechung"))
    private val billable = TagDto(3, t("Billable", "Abrechenbar"))

    private var nextId = 1

    private fun entry(
        name: String,
        project: ProjectDto?,
        startsAgo: Long,
        duration: Long?,
        tags: List<TagDto> = emptyList(),
    ) = WorkIntervalItemDto(
        id = nextId++,
        name = name,
        projectId = project?.id,
        running = if (duration == null) 1 else 0,
        start = now - startsAgo,
        duration = duration?.toInt(),
        tags = tags,
        userUid = "alex",
        projectName = project?.name,
        projectColor = project?.color,
    )

    private fun dayLabel(epochSecond: Long): String =
        DateTimeFormatter
            .ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(locale)
            .format(Instant.ofEpochSecond(epochSecond).atZone(ZoneId.systemDefault()))

    /** The Timer's newest day, where the running entry is. */
    val firstDayLabel: String get() = dayLabel(now - RUNNING_SINCE)

    private fun workIntervals(): WorkIntervalsResponse {
        val running = entry(t("Landing page layout", "Layout der Startseite"), website, RUNNING_SINCE, null, listOf(billable))
        val entries =
            listOf(
                running,
                entry(t("Code review", "Code-Review"), app, 2 * HOUR, 45 * MINUTE, listOf(review, billable)),
                entry(t("Customer call", "Kundengespräch"), support, 3 * HOUR, 30 * MINUTE, listOf(meeting)),
                entry(t("Bug fixing", "Fehlerbehebung"), app, 5 * HOUR, 80 * MINUTE, listOf(billable)),
                entry(t("Bug fixing", "Fehlerbehebung"), app, 7 * HOUR, 55 * MINUTE, listOf(billable)),
                entry(t("Sprint planning", "Sprintplanung"), internal, 26 * HOUR, 60 * MINUTE, listOf(meeting)),
                entry(t("API integration", "API-Anbindung"), website, 28 * HOUR, 150 * MINUTE, listOf(billable)),
                entry(t("Ticket triage", "Ticket-Sichtung"), support, 31 * HOUR, 40 * MINUTE),
                entry(t("Documentation", "Dokumentation"), internal, 50 * HOUR, 90 * MINUTE),
            )
        val days =
            entries
                .groupBy { dayLabel(it.start) }
                .mapValues { (_, dayEntries) ->
                    dayEntries
                        .groupBy { it.name }
                        .mapValues { (_, group) -> DayGroupDto(group, group.sumOf { it.duration ?: 0 }) }
                }
        return WorkIntervalsResponse(
            running =
                listOf(
                    RunningIntervalDto(running.id, running.name, projectId = running.projectId, start = running.start, running = 1),
                ),
            days = days,
            now = now,
        )
    }

    private fun dashboardReport() =
        ReportResponse(
            listOf(
                ReportItemDto(project = website.name, client = acme.name, totalDuration = 14 * HOUR + 20 * MINUTE, cost = 129_000),
                ReportItemDto(project = app.name, client = acme.name, totalDuration = 11 * HOUR + 5 * MINUTE, cost = 99_750),
                ReportItemDto(project = support.name, client = northwind.name, totalDuration = 6 * HOUR + 40 * MINUTE, cost = 48_000),
                ReportItemDto(project = internal.name, totalDuration = 4 * HOUR + 15 * MINUTE),
            ),
        )

    private fun reportsReport(): ReportResponse {
        fun day(daysAgo: Long) =
            Instant
                .ofEpochSecond(now - daysAgo * 24 * HOUR)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .toString()
        return ReportResponse(
            listOf(
                ReportItemDto(
                    name = t("API integration", "API-Anbindung"),
                    project = website.name,
                    client = acme.name,
                    userUid = "alex",
                    ftime = day(1),
                    totalDuration =
                        150 * MINUTE,
                    cost = 22_500,
                ),
                ReportItemDto(
                    name = t("Bug fixing", "Fehlerbehebung"),
                    project = app.name,
                    client = acme.name,
                    userUid = "alex",
                    ftime = day(0),
                    totalDuration =
                        135 * MINUTE,
                    cost = 20_250,
                ),
                ReportItemDto(
                    name = t("Code review", "Code-Review"),
                    project = app.name,
                    client = acme.name,
                    userUid = "sam",
                    ftime = day(0),
                    totalDuration =
                        45 * MINUTE,
                    cost = 6_750,
                ),
                ReportItemDto(
                    name = t("Customer call", "Kundengespräch"),
                    project = support.name,
                    client = northwind.name,
                    userUid = "alex",
                    ftime = day(0),
                    totalDuration =
                        30 * MINUTE,
                    cost = 4_000,
                ),
                ReportItemDto(
                    name = t("Ticket triage", "Ticket-Sichtung"),
                    project = support.name,
                    client = northwind.name,
                    userUid = "sam",
                    ftime = day(1),
                    totalDuration =
                        40 * MINUTE,
                    cost = 5_350,
                ),
                ReportItemDto(
                    name = t("Sprint planning", "Sprintplanung"),
                    project = internal.name,
                    userUid = "alex",
                    ftime = day(1),
                    totalDuration =
                        60 * MINUTE,
                ),
                ReportItemDto(
                    name = t("Documentation", "Dokumentation"),
                    project = internal.name,
                    userUid = "sam",
                    ftime = day(2),
                    totalDuration =
                        90 * MINUTE,
                ),
                // Enough rows that the screenshot can scroll the totals to the top.
                ReportItemDto(
                    name = t("Release testing", "Release-Tests"),
                    project = app.name,
                    client = acme.name,
                    userUid = "sam",
                    ftime = day(2),
                    totalDuration = 110 * MINUTE,
                    cost = 16_500,
                ),
                ReportItemDto(
                    name = t("Content migration", "Inhaltsmigration"),
                    project = website.name,
                    client = acme.name,
                    userUid = "alex",
                    ftime = day(2),
                    totalDuration = 75 * MINUTE,
                    cost = 11_250,
                ),
                ReportItemDto(
                    name = t("Onboarding call", "Onboarding-Termin"),
                    project = support.name,
                    client = northwind.name,
                    userUid = "alex",
                    ftime = day(3),
                    totalDuration = 50 * MINUTE,
                    cost = 6_650,
                ),
            ),
        )
    }

    private fun goals() =
        GoalsResponse(
            listOf(
                GoalDto(
                    1,
                    "alex",
                    website.id,
                    website.name,
                    20,
                    "Weekly",
                    workedHoursCurrentPeriod = 14.3,
                    remainingHours = 5.7,
                    totalRemainingHours = 5.7,
                ),
                GoalDto(
                    2,
                    "alex",
                    app.id,
                    app.name,
                    15,
                    "Weekly",
                    workedHoursCurrentPeriod = 11.1,
                    remainingHours = 3.9,
                    totalRemainingHours = 3.9,
                ),
                GoalDto(
                    3,
                    "alex",
                    support.id,
                    support.name,
                    40,
                    "Monthly",
                    workedHoursCurrentPeriod = 26.7,
                    remainingHours = 13.3,
                    debtHours = 2.0,
                    totalRemainingHours = 15.3,
                ),
            ),
        )

    fun applyTo(api: FakeTimeTrackerApi) {
        api.workIntervalsResponse = workIntervals()
        api.projectsResponse = ProjectsResponse(listOf(website, app, support, internal))
        api.clientsResponse = ClientsResponse(listOf(acme, northwind))
        api.tagsResponse = TagsResponse(listOf(review, meeting, billable))
        api.goalsResponse = goals()
    }

    fun applyDashboard(api: FakeTimeTrackerApi) {
        api.reportResponse = dashboardReport()
    }

    fun applyReports(api: FakeTimeTrackerApi) {
        api.reportResponse = reportsReport()
    }
}
