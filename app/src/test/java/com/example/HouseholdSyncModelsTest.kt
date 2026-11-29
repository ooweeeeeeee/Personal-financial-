package com.example

import com.example.data.DailySpend
import com.example.data.FinanceProfile
import com.example.data.FinanceSummary
import com.example.data.HouseholdPartner
import com.example.data.HouseholdSyncMode
import com.example.data.HouseholdSyncStatus
import com.example.data.MonthlyBill
import com.example.data.SpendImportance
import com.example.data.formatInviteCodeDisplay
import com.example.data.normalizeInviteCode
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class HouseholdSyncModelsTest {

    @Test
    fun inviteCode_normalizesAndFormatsCleanly() {
        assertEquals("A7K9M2", normalizeInviteCode(" a7k-9m2 "))
        assertEquals("A7K-9M2", formatInviteCodeDisplay("a7k9m2"))
    }

    @Test
    fun householdSyncStatus_identifiesHostAndGuestCorrectly() {
        val solo = HouseholdSyncStatus(
            myUid = "emili_1",
            activeLedgerUid = "emili_1",
            mode = HouseholdSyncMode.SOLO,
            myDisplayName = "Emili"
        )
        assertFalse(solo.isSharedActive)
        assertFalse(solo.isPartnerGuest)

        val hostWithPartner = solo.copy(
            mode = HouseholdSyncMode.HOST,
            partners = listOf(
                HouseholdPartner(
                    id = "andrew_2",
                    hostUid = "emili_1",
                    partnerUid = "andrew_2",
                    partnerName = "Andrew",
                    hostName = "Emili",
                    inviteCode = "A7K9M2"
                )
            )
        )
        assertTrue(hostWithPartner.isSharedActive)
        assertFalse(hostWithPartner.isPartnerGuest)
        assertEquals("Andrew", hostWithPartner.connectedWithSummary)

        val partnerGuest = HouseholdSyncStatus(
            myUid = "andrew_2",
            activeLedgerUid = "emili_1",
            mode = HouseholdSyncMode.PARTNER,
            myDisplayName = "Andrew",
            hostName = "Emili"
        )
        assertTrue(partnerGuest.isSharedActive)
        assertTrue(partnerGuest.isPartnerGuest)
        assertEquals("Emili", partnerGuest.connectedWithSummary)
    }

    @Test
    fun financeSummary_computesLatestPartnerActivityAcrossCollections() {
        val t1 = Timestamp(Date(1_700_000_000_000L))
        val t2 = Timestamp(Date(1_700_000_060_000L))
        val t3 = Timestamp(Date(1_700_000_120_000L))

        val summary = FinanceSummary(
            profile = FinanceProfile(
                userId = "emili_1",
                bankBalance = 2100.0,
                updatedByName = "Emili",
                lastActionSummary = "Updated Bank to $2,100.00",
                updatedAt = t1
            ),
            payStreams = emptyList(),
            bills = listOf(
                MonthlyBill(
                    id = "bill_rent",
                    userId = "emili_1",
                    name = "Rent",
                    amount = 2150.0,
                    paid = true,
                    updatedByName = "Emili",
                    updatedAt = t2
                )
            ),
            dailySpends = listOf(
                DailySpend(
                    id = "spend_1",
                    userId = "emili_1",
                    amount = 14.50,
                    itemName = "Groceries",
                    importance = SpendImportance.NECESSITY.name,
                    loggedByUid = "andrew_2",
                    loggedByName = "Andrew",
                    updatedByName = "Andrew",
                    updatedAt = t3
                )
            )
        )

        val latest = summary.latestActivity
        assertNotNull(latest)
        assertEquals("Andrew", latest?.actorName)
        assertEquals("Andrew • Logged Groceries ($14.50)", latest?.formattedSummary)
        assertEquals("Andrew", summary.dailySpends.first().displayAuthorName)
    }
}
