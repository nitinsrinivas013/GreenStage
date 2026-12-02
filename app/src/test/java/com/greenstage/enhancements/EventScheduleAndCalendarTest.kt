package com.greenstage.enhancements

import com.greenstage.data.model.Event
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.EventScheduleHelper
import com.greenstage.data.model.EventTimingStatus
import com.greenstage.data.source.mock.MockAuthRepository
import com.greenstage.data.source.mock.MockCommunityRepository
import com.greenstage.data.source.mock.MockDataSource
import com.greenstage.data.source.mock.MockEventRepository
import com.greenstage.data.source.mock.MockUserRepository
import com.greenstage.ui.admin.createevent.CreateEventViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

class EventScheduleAndCalendarTest {

    private val zone = ZoneId.of("UTC")

    @Test
    fun scheduleValidationAcceptsValidFutureAndRejectsPastEqualAndReversedTimes() {
        val today = LocalDate.of(2026, 12, 10)
        val futureDate = LocalDate.of(2026, 12, 15)
        val pastDate = LocalDate.of(2026, 12, 9)

        val valid = EventScheduleHelper.validateSchedule(
            date = futureDate,
            startTime = LocalTime.of(14, 0),
            endTime = LocalTime.of(17, 0),
            today = today,
            zoneId = zone
        )
        assertTrue(valid.isValid)
        assertNotNull(valid.startMillis)
        assertNotNull(valid.endMillis)
        assertTrue(valid.endMillis!! > valid.startMillis!!)
        assertEquals("2026-12-15", EventScheduleHelper.toEventDateString(futureDate))
        assertEquals("14:00", EventScheduleHelper.toTime24String(LocalTime.of(14, 0)))
        assertEquals("17:00", EventScheduleHelper.toTime24String(LocalTime.of(17, 0)))

        val past = EventScheduleHelper.validateSchedule(
            date = pastDate,
            startTime = LocalTime.of(14, 0),
            endTime = LocalTime.of(17, 0),
            today = today,
            zoneId = zone
        )
        assertFalse(past.isValid)
        assertNotNull(past.dateError)

        val equal = EventScheduleHelper.validateSchedule(
            date = futureDate,
            startTime = LocalTime.of(14, 0),
            endTime = LocalTime.of(14, 0),
            today = today,
            zoneId = zone
        )
        assertFalse(equal.isValid)
        assertNotNull(equal.timeError)

        val reversed = EventScheduleHelper.validateSchedule(
            date = futureDate,
            startTime = LocalTime.of(17, 0),
            endTime = LocalTime.of(14, 0),
            today = today,
            zoneId = zone
        )
        assertFalse(reversed.isValid)
        assertNotNull(reversed.timeError)
    }

    @Test
    fun missingScheduleFallsBackSafelyAndTimingStatusReflectsActualTimes() {
        val missingEvent = Event(
            id = "legacy-1",
            title = "Legacy Event",
            description = "Created before schedule fields",
            category = "Tech",
            venue = "Hall",
            startAt = 0L,
            endAt = 0L,
            imageUrl = null,
            communityId = "c1",
            createdBy = "u1",
            createdAt = 1000L,
            updatedAt = 1000L,
            isPublished = true
        )
        assertEquals("Schedule not available", EventScheduleHelper.formatScheduleLine(missingEvent, zone))
        assertNull(EventScheduleHelper.resolveTimingStatus(missingEvent, nowMillis = 5000L))

        val scheduled = missingEvent.copy(
            id = "sched-1",
            startAt = 1_800_000_000_000L,
            endAt = 1_800_007_200_000L,
            eventDate = "2027-01-15",
            startTime = "10:00",
            endTime = "12:00"
        )
        assertEquals(EventTimingStatus.UPCOMING, EventScheduleHelper.resolveTimingStatus(scheduled, 1_799_999_999_000L))
        assertEquals(EventTimingStatus.ONGOING, EventScheduleHelper.resolveTimingStatus(scheduled, 1_800_003_600_000L))
        assertEquals(EventTimingStatus.COMPLETED, EventScheduleHelper.resolveTimingStatus(scheduled, 1_800_009_000_000L))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun createEditAndCalendarDateMappingPreserveIsolatedEventSchedules() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val ds = MockDataSource()
            val auth = MockAuthRepository(ds)
            val eventRepo = MockEventRepository(ds, demoMode = true)
            val commRepo = MockCommunityRepository(ds)
            val userRepo = MockUserRepository(ds)

            auth.login("admin@greenstage.demo", "demo123").getOrThrow()
            val vm = CreateEventViewModel(
                eventRepository = eventRepo,
                communityRepository = commRepo,
                userRepository = userRepo,
                demoMode = true
            )

            val date1 = LocalDate.of(2027, 3, 15)
            val date2 = LocalDate.of(2027, 4, 2)
            val v1 = EventScheduleHelper.validateSchedule(date1, LocalTime.of(14, 0), LocalTime.of(17, 0), LocalDate.of(2027, 1, 1), zone)
            val v2 = EventScheduleHelper.validateSchedule(date2, LocalTime.of(10, 0), LocalTime.of(12, 0), LocalDate.of(2027, 1, 1), zone)

            vm.createEvent("March Event", "Desc 1", "Tech", "Hall A", v1.startMillis!!, v1.endMillis!!, true)
            vm.createEvent("April Event", "Desc 2", "Arts", "Hall B", v2.startMillis!!, v2.endMillis!!, true)

            val owned = eventRepo.getOwnedCommunityEvents().getOrThrow()
            val e1 = owned.first { it.title == "March Event" }
            val e2 = owned.first { it.title == "April Event" }

            // Editing e1 schedule leaves e2 untouched
            val newDate1 = LocalDate.of(2027, 3, 20)
            val v1Updated = EventScheduleHelper.validateSchedule(newDate1, LocalTime.of(15, 0), LocalTime.of(18, 0), LocalDate.of(2027, 1, 1), zone)
            eventRepo.updateEvent(
                e1.copy(
                    startAt = v1Updated.startMillis!!,
                    endAt = v1Updated.endMillis!!,
                    eventDate = EventScheduleHelper.toEventDateString(newDate1),
                    startTime = "15:00",
                    endTime = "18:00"
                )
            ).getOrThrow()

            // Approve & publish e1 only; keep e2 unpublished
            auth.logout().getOrThrow()
            auth.login("uadmin@greenstage.demo", "demo123").getOrThrow()
            eventRepo.updateApprovalStatus(e1.id, EventApprovalStatus.APPROVED, null, true).getOrThrow()

            val published = eventRepo.getPublishedEvents().getOrThrow()
            val monthMarch = YearMonth.of(2027, 3)
            val monthApril = monthMarch.plusMonths(1)
            assertEquals(YearMonth.of(2027, 4), monthApril)
            assertEquals(monthMarch, monthApril.minusMonths(1))

            // Only published e1 appears on newDate1; unpublished e2 does not appear in calendar
            val marchEvents = EventScheduleHelper.eventsForDate(published, newDate1, zone)
            assertTrue(marchEvents.any { it.id == e1.id })
            assertTrue(EventScheduleHelper.eventsForDate(published, date2, zone).none { it.id == e2.id })
        } finally {
            Dispatchers.resetMain()
        }
    }
}
