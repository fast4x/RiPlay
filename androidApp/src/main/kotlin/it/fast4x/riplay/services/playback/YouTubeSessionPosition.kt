package it.fast4x.riplay.services.playback

/** Owns the YouTube clock exposed to Media3. Access on the player application looper. */
internal class YouTubeSessionPosition {
    companion object {
        /** Validate before the service updates any position, duration or recovery state. */
        fun acceptsSample(currentId: String?, sampleId: String, currentView: Boolean,
                          local: Boolean, value: Float): Boolean =
            currentView && !local && !currentId.isNullOrBlank() && currentId == sampleId &&
                value.isFinite() && value >= 0f
    }

    private var mediaId: String? = null
    private var firstSamplePending = false
    private var reportedMismatch: String? = null

    /** Bind only after the new track's initial position/duration have been prepared. */
    fun bind(id: String?): Boolean {
        if (mediaId == id) return false
        mediaId = id
        firstSamplePending = id != null
        reportedMismatch = null
        return true
    }

    fun owns(id: String?): Boolean = id != null && id == mediaId

    fun consumeFirstSample(id: String?): Boolean {
        if (!owns(id) || !firstSamplePending) return false
        firstSamplePending = false
        return true
    }

    /** At most one diagnostic per new item before it is bound. */
    fun reportMismatch(id: String?): Boolean {
        if (id == null || owns(id) || reportedMismatch == id) return false
        reportedMismatch = id
        return true
    }

    fun clear() {
        mediaId = null
        firstSamplePending = false
        reportedMismatch = null
    }
}
