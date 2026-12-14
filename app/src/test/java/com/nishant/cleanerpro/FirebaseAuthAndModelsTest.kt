package com.nishant.cleanerpro

import com.nishant.cleanerpro.data.remote.CloudCleanupLog
import com.nishant.cleanerpro.data.remote.UserCloudProfile
import com.nishant.cleanerpro.data.remote.normalizePhoneE164
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FirebaseAuthAndModelsTest {

  @Test
  fun normalizePhoneE164_handlesLocalAndCountryCode() {
    assertEquals("+919876543210", normalizePhoneE164("+91", "9876543210"))
    assertEquals("+919876543210", normalizePhoneE164("91", "09876543210"))
    assertEquals("+14155552671", normalizePhoneE164("+1", "(415) 555-2671"))
  }

  @Test
  fun normalizePhoneE164_handlesFullE164InputDirectly() {
    assertEquals("+447911123456", normalizePhoneE164("+91", "+44 7911 123456"))
  }

  @Test
  fun normalizePhoneE164_rejectsInvalidOrShortNumbers() {
    assertNull(normalizePhoneE164("+91", "12345"))
    assertNull(normalizePhoneE164("", "9876543210"))
    assertNull(normalizePhoneE164("+91", "+123"))
  }

  @Test
  fun cloudModels_haveValidDefaultsForFirestoreDeserialization() {
    val profile = UserCloudProfile()
    assertEquals("", profile.id)
    assertEquals("", profile.userId)
    assertEquals("google", profile.authProvider)
    assertEquals(10L, profile.storageGoalFreeGb)
    assertEquals(50L, profile.largeFileThresholdMb)
    assertNull(profile.createdAt)

    val log = CloudCleanupLog()
    assertEquals(0L, log.deletedCount)
    assertEquals(0L, log.reclaimedBytes)
    assertNull(log.updatedAt)
  }
}
