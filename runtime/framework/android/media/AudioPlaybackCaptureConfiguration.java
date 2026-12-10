// Ported from AOSP platform/frameworks/base media/java/android/media/AudioPlaybackCaptureConfiguration.java (Apache
// License 2.0), its mixing rule (AudioMixingRule's criteria) kept as lists of the usages and uids it matches or excludes.
package android.media;

import android.media.projection.MediaProjection;
import com.android.internal.util.Preconditions;
import java.util.ArrayList;

/**
 * Configuration for capturing audio played by other apps (here, by the app itself). When capturing audio signals
 * played by other apps (and yours), you will only capture a mix of the audio signals played by players (such as
 * AudioTrack or MediaPlayer) which present the following characteristics: the usage value MUST be
 * {@link AudioAttributes#USAGE_UNKNOWN} or {@link AudioAttributes#USAGE_GAME} or {@link AudioAttributes#USAGE_MEDIA},
 * and the capture policy set by their app and their attributes MUST allow capture.
 */
public final class AudioPlaybackCaptureConfiguration {
    // the mixing rule's criteria: {rule, value}
    static final int RULE_MATCH_ATTRIBUTE_USAGE = 0x1, RULE_MATCH_UID = 0x4, RULE_EXCLUSION_MASK = 0x8000;
    static final int RULE_EXCLUDE_ATTRIBUTE_USAGE = RULE_EXCLUSION_MASK | RULE_MATCH_ATTRIBUTE_USAGE;
    static final int RULE_EXCLUDE_UID = RULE_EXCLUSION_MASK | RULE_MATCH_UID;
    private final ArrayList<int[]> mCriteria;
    private final MediaProjection mProjection;

    private AudioPlaybackCaptureConfiguration(ArrayList<int[]> criteria, MediaProjection projection) {
        mCriteria = criteria;
        mProjection = projection;
    }

    /** @return the {@code MediaProjection} used to build this object. */
    public MediaProjection getMediaProjection() { return mProjection; }
    /** @return the usages passed to {@link Builder#addMatchingUsage(int)}. */
    public int[] getMatchingUsages() { return values(RULE_MATCH_ATTRIBUTE_USAGE); }
    /** @return the UIDs passed to {@link Builder#addMatchingUid(int)}. */
    public int[] getMatchingUids() { return values(RULE_MATCH_UID); }
    /** @return the usages passed to {@link Builder#excludeUsage(int)}. */
    public int[] getExcludeUsages() { return values(RULE_EXCLUDE_ATTRIBUTE_USAGE); }
    /** @return the UIDs passed to {@link Builder#excludeUid(int)}. */
    public int[] getExcludeUids() { return values(RULE_EXCLUDE_UID); }

    private int[] values(int rule) {
        return mCriteria.stream().filter(c -> c[0] == rule).mapToInt(c -> c[1]).toArray();
    }

    /** (runtime) whether the rules admit the app's own uid (else the capture hears nothing) */
    boolean a2w$admitsUid(int uid) {
        int[] match = getMatchingUids(), exclude = getExcludeUids();
        for (int u : exclude) if (u == uid) return false;
        if (match.length == 0) return true;
        for (int u : match) if (u == uid) return true;
        return false;
    }
    /** (runtime) the usages, comma-separated */
    static String a2w$list(int[] values) {
        StringBuilder b = new StringBuilder();
        for (int v : values) { if (b.length() > 0) b.append(','); b.append(v); }
        return b.toString();
    }

    /** Builder class for {@link AudioPlaybackCaptureConfiguration} objects. */
    public static final class Builder {
        private static final int MATCH_TYPE_UNSPECIFIED = 0;
        private static final int MATCH_TYPE_INCLUSIVE = 1;
        private static final int MATCH_TYPE_EXCLUSIVE = 2;
        private static final String ERROR_MESSAGE_MISMATCHED_RULES = "Inclusive and exclusive usage rules cannot be combined";
        private static final String ERROR_MESSAGE_NON_AUDIO_PROJECTION = "MediaProjection can not project audio";

        private final ArrayList<int[]> mCriteria = new ArrayList<>();
        private final MediaProjection mProjection;
        private int mUsageMatchType = MATCH_TYPE_UNSPECIFIED;
        private int mUidMatchType = MATCH_TYPE_UNSPECIFIED;

        /** @param projection A MediaProjection that supports audio projection. */
        public Builder(MediaProjection projection) {
            Preconditions.checkNotNull(projection);
            try {
                Preconditions.checkArgument(projection.getProjection().canProjectAudio(), ERROR_MESSAGE_NON_AUDIO_PROJECTION);
            } catch (android.os.RemoteException e) {
                throw e.rethrowFromSystemServer();
            }
            mProjection = projection;
        }

        private void add(int rule, int value) {
            for (int[] c : mCriteria) {
                if (c[1] == value && (c[0] & ~RULE_EXCLUSION_MASK) == (rule & ~RULE_EXCLUSION_MASK)) {
                    if (c[0] == rule) return;   // (the same criterion again)
                    throw new IllegalArgumentException("Contradictory rule exists for " + value);
                }
            }
            mCriteria.add(new int[] {rule, value});
        }

        /** Only capture audio output with the given {@link AudioAttributes} usage. Multiple usages can be matched. */
        public Builder addMatchingUsage(int usage) {
            Preconditions.checkState(mUsageMatchType != MATCH_TYPE_EXCLUSIVE, ERROR_MESSAGE_MISMATCHED_RULES);
            add(RULE_MATCH_ATTRIBUTE_USAGE, new AudioAttributes.Builder().setUsage(usage).build().getUsage());
            mUsageMatchType = MATCH_TYPE_INCLUSIVE;
            return this;
        }
        /** Only capture audio output by app with the matching {@code uid}. Multiple UIDs can be matched. */
        public Builder addMatchingUid(int uid) {
            Preconditions.checkState(mUidMatchType != MATCH_TYPE_EXCLUSIVE, ERROR_MESSAGE_MISMATCHED_RULES);
            add(RULE_MATCH_UID, uid);
            mUidMatchType = MATCH_TYPE_INCLUSIVE;
            return this;
        }
        /** Only capture audio output that does not match the given {@link AudioAttributes} usage. */
        public Builder excludeUsage(int usage) {
            Preconditions.checkState(mUsageMatchType != MATCH_TYPE_INCLUSIVE, ERROR_MESSAGE_MISMATCHED_RULES);
            add(RULE_EXCLUDE_ATTRIBUTE_USAGE, new AudioAttributes.Builder().setUsage(usage).build().getUsage());
            mUsageMatchType = MATCH_TYPE_EXCLUSIVE;
            return this;
        }
        /** Only capture audio output by apps that do not have the matching {@code uid}. */
        public Builder excludeUid(int uid) {
            Preconditions.checkState(mUidMatchType != MATCH_TYPE_INCLUSIVE, ERROR_MESSAGE_MISMATCHED_RULES);
            add(RULE_EXCLUDE_UID, uid);
            mUidMatchType = MATCH_TYPE_EXCLUSIVE;
            return this;
        }
        /** Builds the configuration instance. */
        public AudioPlaybackCaptureConfiguration build() {
            return new AudioPlaybackCaptureConfiguration(new ArrayList<>(mCriteria), mProjection);
        }
    }
}
