package com.ariaboost.app.component.sdk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SdkPolicyEngineTest {
    private val validRecord = SdkAppRecord(
        packageName = "com.example.client",
        appLabel = "Client",
        sha256Signature = "AA:BB:CC:DD",
        enabled = true,
        signatureChanged = false,
        grantedPermissions = setOf(SdkPermission.ADD, SdkPermission.VIEW),
    )

    @Test
    fun masterSwitchDisabledDeniesAll() {
        val decision = SdkPolicyEngine.authorize(
            masterEnabled = false,
            existing = validRecord,
            actualSha256 = "AA:BB:CC:DD",
            requiredPermission = SdkPermission.ADD,
        )
        assertFalse(decision.allowed)
    }

    @Test
    fun unknownAppIsDenied() {
        val decision = SdkPolicyEngine.authorize(
            masterEnabled = true,
            existing = null,
            actualSha256 = "AA:BB:CC:DD",
            requiredPermission = SdkPermission.ADD,
        )
        assertFalse(decision.allowed)
        assertEquals(SignatureCheckResult.UNKNOWN_NEW_APP, decision.signatureStatus)
    }

    @Test
    fun changedSignatureIsFlaggedAndDenied() {
        val decision = SdkPolicyEngine.authorize(
            masterEnabled = true,
            existing = validRecord,
            actualSha256 = "11:22:33:44",
            requiredPermission = SdkPermission.ADD,
        )
        assertFalse(decision.allowed)
        assertEquals(SignatureCheckResult.CHANGED_SIGNATURE, decision.signatureStatus)
    }

    @Test
    fun matchingSignatureWithPermissionIsAllowed() {
        val decision = SdkPolicyEngine.authorize(
            masterEnabled = true,
            existing = validRecord,
            actualSha256 = "aa:bb:cc:dd",
            requiredPermission = SdkPermission.ADD,
        )
        assertTrue(decision.allowed)
        assertEquals(SignatureCheckResult.MATCHED, decision.signatureStatus)
    }

    @Test
    fun missingPermissionIsDenied() {
        val decision = SdkPolicyEngine.authorize(
            masterEnabled = true,
            existing = validRecord,
            actualSha256 = "AA:BB:CC:DD",
            requiredPermission = SdkPermission.DELETE_FILES,
        )
        assertFalse(decision.allowed)
    }

    @Test
    fun ownOnlyAccessBlocksOtherPackageDownloads() {
        assertTrue(SdkPolicyEngine.canAccessDownload(validRecord, "com.example.client"))
        assertFalse(SdkPolicyEngine.canAccessDownload(validRecord, "com.other.app"))
        val allAccess = validRecord.copy(
            grantedPermissions = validRecord.grantedPermissions + SdkPermission.ALL_DOWNLOADS,
        )
        assertTrue(SdkPolicyEngine.canAccessDownload(allAccess, "com.other.app"))
    }
}
