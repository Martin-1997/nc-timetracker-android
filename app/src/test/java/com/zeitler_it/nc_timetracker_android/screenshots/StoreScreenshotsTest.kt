package com.zeitler_it.nc_timetracker_android.screenshots

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.zeitler_it.nc_timetracker_android.R
import com.zeitler_it.nc_timetracker_android.data.local.InMemoryFoldedGroupsStore
import com.zeitler_it.nc_timetracker_android.data.repository.ClientsRepository
import com.zeitler_it.nc_timetracker_android.data.repository.GoalsRepository
import com.zeitler_it.nc_timetracker_android.data.repository.ProjectsRepository
import com.zeitler_it.nc_timetracker_android.data.repository.ReportsRepository
import com.zeitler_it.nc_timetracker_android.data.repository.TagsRepository
import com.zeitler_it.nc_timetracker_android.data.repository.TimerRepository
import com.zeitler_it.nc_timetracker_android.fakes.FakeClientsCache
import com.zeitler_it.nc_timetracker_android.fakes.FakeProjectsCache
import com.zeitler_it.nc_timetracker_android.fakes.FakeTagsCache
import com.zeitler_it.nc_timetracker_android.fakes.FakeTimeTrackerApi
import com.zeitler_it.nc_timetracker_android.ui.dashboard.DashboardScreen
import com.zeitler_it.nc_timetracker_android.ui.dashboard.DashboardViewModel
import com.zeitler_it.nc_timetracker_android.ui.goals.GoalsScreen
import com.zeitler_it.nc_timetracker_android.ui.goals.GoalsViewModel
import com.zeitler_it.nc_timetracker_android.ui.main.MainScaffold
import com.zeitler_it.nc_timetracker_android.ui.navigation.Destination
import com.zeitler_it.nc_timetracker_android.ui.reports.ReportsScreen
import com.zeitler_it.nc_timetracker_android.ui.reports.ReportsViewModel
import com.zeitler_it.nc_timetracker_android.ui.theme.TimeTrackerTheme
import com.zeitler_it.nc_timetracker_android.ui.timer.TimerScreen
import com.zeitler_it.nc_timetracker_android.ui.timer.TimerViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the store screenshots with the real screens and ViewModels on
 * the JVM; only [FakeTimeTrackerApi] with [StoreSampleData] stands in for
 * the server. 360x720 dp at xxhdpi gives 1080x2160 px: a common phone
 * width, and 2:1, the tallest shape Google Play accepts.
 *
 * Normal test runs only render the screens. To write the PNGs to
 * fastlane/metadata/android/<locale>/images/phoneScreenshots/, run
 * `./gradlew recordRoborazziDebug --tests '*StoreScreenshots*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class StoreScreenshotsTest(
    private val locale: String,
) {
    @get:Rule
    val composeRule = createComposeRule()

    private val api = FakeTimeTrackerApi()
    private val sample = StoreSampleData(german = locale == "de-DE")

    init {
        sample.applyTo(api)
    }

    private val projectsRepository = ProjectsRepository(api, FakeProjectsCache())
    private val clientsRepository = ClientsRepository(api, FakeClientsCache())
    private val tagsRepository = TagsRepository(api, FakeTagsCache())

    private fun capture(
        fileName: String,
        destination: Destination,
        @StringRes title: Int,
        beforeCapture: () -> Unit = {},
        screen: @Composable (Modifier) -> Unit,
    ) {
        composeRule.setContent {
            TimeTrackerTheme(darkTheme = false) {
                MainScaffold(
                    currentDestination = destination,
                    title = stringResource(title),
                    isAdmin = false,
                    onNavigate = {},
                    onSignOut = {},
                    content = screen,
                )
            }
        }
        composeRule.waitForIdle()
        beforeCapture()
        composeRule.waitForIdle()
        composeRule
            .onRoot()
            .captureRoboImage("../fastlane/metadata/android/$locale/images/phoneScreenshots/$fileName")
    }

    private fun timerViewModel() = TimerViewModel(TimerRepository(api), projectsRepository, tagsRepository, InMemoryFoldedGroupsStore())

    @Test
    fun timer() {
        val viewModel = timerViewModel()
        capture("1_timer.png", Destination.Timer, R.string.nav_timer) { TimerScreen(it, viewModel) }
    }

    @Test
    fun timerEntries() {
        val viewModel = timerViewModel()
        capture(
            "2_timer_entries.png",
            Destination.Timer,
            R.string.nav_timer,
            beforeCapture = {
                composeRule.onNode(hasScrollToKeyAction()).performScrollToKey("day-${sample.firstDayLabel}")
            },
        ) { TimerScreen(it, viewModel) }
    }

    @Test
    fun dashboard() {
        sample.applyDashboard(api)
        val viewModel = DashboardViewModel(ReportsRepository(api))
        capture("3_dashboard.png", Destination.Dashboard, R.string.nav_dashboard) { DashboardScreen(it, viewModel) }
    }

    @Test
    fun reports() {
        sample.applyReports(api)
        val viewModel = ReportsViewModel(ReportsRepository(api), projectsRepository, clientsRepository)
        capture(
            "4_reports.png",
            Destination.Reports,
            R.string.nav_reports,
            // Past the filters to the totals and rows, which scroll with them;
            // then past the list's top padding, which still showed the
            // bottom edge of the export buttons.
            beforeCapture = {
                val list = composeRule.onNode(hasScrollToKeyAction())
                list.performScrollToKey("totals")
                val padding = with(composeRule.density) { 16.dp.toPx() }
                list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, padding) }
            },
        ) { ReportsScreen(it, viewModel) }
    }

    @Test
    fun goals() {
        val viewModel = GoalsViewModel(GoalsRepository(api), projectsRepository)
        capture("5_goals.png", Destination.Goals, R.string.nav_goals) { GoalsScreen(it, viewModel) }
    }
}

/** Robolectric needs Java 21 for SDK 35 and later; the build uses Java 17.
 *  Compose draws the screens the same on 34. */
private const val SCREENSHOT_SDK = 34

@Config(sdk = [SCREENSHOT_SDK], qualifiers = "en-rUS-w360dp-h720dp-xxhdpi")
class EnglishStoreScreenshotsTest : StoreScreenshotsTest("en-US")

@Config(sdk = [SCREENSHOT_SDK], qualifiers = "de-rDE-w360dp-h720dp-xxhdpi")
class GermanStoreScreenshotsTest : StoreScreenshotsTest("de-DE")
