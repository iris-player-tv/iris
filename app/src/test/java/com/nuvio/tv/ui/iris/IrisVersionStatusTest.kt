package com.nuvio.tv.ui.iris

import com.nuvio.tv.R
import com.nuvio.tv.core.iris.IrisAudioVersion
import com.nuvio.tv.core.stream.SourcePrefetchPhase
import com.nuvio.tv.core.stream.SourcePrefetchSignal
import com.nuvio.tv.domain.model.StreamDebridCacheState
import com.nuvio.tv.ui.iris.detail.IrisVersionTone
import com.nuvio.tv.ui.iris.detail.irisVersionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IrisVersionStatusTest {
    private fun signal(
        phase: SourcePrefetchPhase,
        version: IrisAudioVersion? = null,
        cache: StreamDebridCacheState? = null,
        verified: Boolean = false
    ) = SourcePrefetchSignal("k", phase, null, version = version, versionVerified = verified, cacheState = cache)

    @Test
    fun `nothing to say while searching or without a signal`() {
        assertNull(irisVersionStatus(null))
        assertNull(irisVersionStatus(signal(SourcePrefetchPhase.SEARCHING)))
    }

    @Test
    fun `another movie comes before everything`() {
        val wrong = signal(SourcePrefetchPhase.READY, IrisAudioVersion.VFF, verified = true).copy(identitySuspect = true)
        assertEquals(R.string.iris_version_identity, irisVersionStatus(wrong)?.text)
    }

    @Test
    fun `no version is its own state`() {
        assertEquals(R.string.iris_version_none, irisVersionStatus(signal(SourcePrefetchPhase.EMPTY))?.text)
    }

    @Test
    fun `language comes before the cache`() {
        val vfq = irisVersionStatus(signal(SourcePrefetchPhase.RANKED, IrisAudioVersion.VFQ, StreamDebridCacheState.NOT_CACHED))
        assertEquals(R.string.iris_version_vfq, vfq?.text)
        assertEquals(IrisVersionTone.WARN, vfq?.tone)
        val vff = irisVersionStatus(signal(SourcePrefetchPhase.RANKED, IrisAudioVersion.VFF, StreamDebridCacheState.NOT_CACHED))
        assertEquals(R.string.iris_version_not_cached, vff?.text)
    }

    @Test
    fun `a bare french is never shown as a France dub`() {
        val vf = irisVersionStatus(signal(SourcePrefetchPhase.READY, IrisAudioVersion.VF))
        assertEquals(R.string.iris_version_vf_unknown, vf?.text)
        assertEquals(IrisVersionTone.INFO, vf?.tone)
        val declared = irisVersionStatus(signal(SourcePrefetchPhase.READY, IrisAudioVersion.VFF, StreamDebridCacheState.CACHED))
        assertEquals(R.string.iris_version_vff_declared, declared?.text)
        assertEquals(IrisVersionTone.INFO, declared?.tone)
        val ok = irisVersionStatus(signal(SourcePrefetchPhase.READY, IrisAudioVersion.VFF, StreamDebridCacheState.CACHED, verified = true))
        assertEquals(R.string.iris_version_vff_verified, ok?.text)
        assertEquals(IrisVersionTone.OK, ok?.tone)
    }
}
