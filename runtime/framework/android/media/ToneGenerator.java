// From AOSP (frameworks/base/media/java/android/media/ToneGenerator.java, Apache License 2.0); the native
// ToneGenerator (frameworks/av, ToneGenerator.cpp) written again below.
// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/java/android/media/ToneGenerator.java (Apache License 2.0); annotations removed.
/*
 * Copyright (C) 2008 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package android.media;



/**
 * This class provides methods to play DTMF tones (ITU-T Recommendation Q.23),
 * call supervisory tones (3GPP TS 22.001, CEPT) and proprietary tones (3GPP TS 31.111).
 * Depending on call state and routing options, tones are mixed to the downlink audio
 * or output to the speaker phone or headset.
 * This API is not for generating tones over the uplink audio path.
 */
public class ToneGenerator
{

    /* Values for toneType parameter of ToneGenerator() constructor */
    /*
     * List of all available tones: These constants must be kept consistant with
     * the enum in ToneGenerator C++ class.     */

    /**
     * Default value for an unknown or unspecified tone.
     * @hide
     */
    public static final int TONE_UNKNOWN = -1;

    /**
     * DTMF tone for key 0: 1336Hz, 941Hz, continuous</p>
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_0 = 0;
    /**
     * DTMF tone for key 1: 1209Hz, 697Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_1 = 1;
    /**
     * DTMF tone for key 2: 1336Hz, 697Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_2 = 2;
    /**
     * DTMF tone for key 3: 1477Hz, 697Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_3 = 3;
    /**
     * DTMF tone for key 4: 1209Hz, 770Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_4 = 4;
    /**
     * DTMF tone for key 5: 1336Hz, 770Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_5 = 5;
    /**
     * DTMF tone for key 6: 1477Hz, 770Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_6 = 6;
    /**
     * DTMF tone for key 7: 1209Hz, 852Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_7 = 7;
    /**
     * DTMF tone for key 8: 1336Hz, 852Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_8 = 8;
    /**
     * DTMF tone for key 9: 1477Hz, 852Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_9 = 9;
    /**
     * DTMF tone for key *: 1209Hz, 941Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_S = 10;
    /**
     * DTMF tone for key #: 1477Hz, 941Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_P = 11;
    /**
     * DTMF tone for key A: 1633Hz, 697Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_A = 12;
    /**
     * DTMF tone for key B: 1633Hz, 770Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_B = 13;
    /**
     * DTMF tone for key C: 1633Hz, 852Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_C = 14;
    /**
     * DTMF tone for key D: 1633Hz, 941Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_DTMF_D = 15;
    /**
     * Call supervisory tone, Dial tone:
     *      CEPT:           425Hz, continuous
     *      ANSI (IS-95):   350Hz+440Hz, continuous
     *      JAPAN:          400Hz, continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_SUP_DIAL = 16;
    /**
     * Call supervisory tone, Busy:
     *      CEPT:           425Hz, 500ms ON, 500ms OFF...
     *      ANSI (IS-95):   480Hz+620Hz, 500ms ON, 500ms OFF...
     *      JAPAN:          400Hz, 500ms ON, 500ms OFF...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_SUP_BUSY = 17;
    /**
     * Call supervisory tone, Congestion:
     *      CEPT, JAPAN:    425Hz, 200ms ON, 200ms OFF...
     *      ANSI (IS-95):   480Hz+620Hz, 250ms ON, 250ms OFF...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_SUP_CONGESTION = 18;
    /**
     * Call supervisory tone, Radio path acknowlegment :
     *      CEPT, ANSI:    425Hz, 200ms ON
     *      JAPAN:         400Hz, 1s ON, 2s OFF...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_SUP_RADIO_ACK = 19;
    /**
     * Call supervisory tone, Radio path not available: 425Hz, 200ms ON, 200 OFF 3 bursts
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_SUP_RADIO_NOTAVAIL = 20;
    /**
     * Call supervisory tone, Error/Special info: 950Hz+1400Hz+1800Hz, 330ms ON, 1s OFF...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_SUP_ERROR = 21;
    /**
     * Call supervisory tone, Call Waiting:
     *      CEPT, JAPAN:    425Hz, 200ms ON, 600ms OFF, 200ms ON, 3s OFF...
     *      ANSI (IS-95):   440 Hz, 300 ms ON, 9.7 s OFF,
     *                      (100 ms ON, 100 ms OFF, 100 ms ON, 9.7s OFF ...)
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_SUP_CALL_WAITING = 22;
    /**
     * Call supervisory tone, Ring Tone:
     *      CEPT, JAPAN:    425Hz, 1s ON, 4s OFF...
     *      ANSI (IS-95):   440Hz + 480Hz, 2s ON, 4s OFF...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_SUP_RINGTONE = 23;
    /**
     * Proprietary tone, general beep: 400Hz+1200Hz, 35ms ON
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_PROP_BEEP = 24;
    /**
     * Proprietary tone, positive acknowlegement: 1200Hz, 100ms ON, 100ms OFF 2 bursts
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_PROP_ACK = 25;
    /**
     * Proprietary tone, negative acknowlegement: 300Hz+400Hz+500Hz, 400ms ON
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_PROP_NACK = 26;
    /**
     * Proprietary tone, prompt tone: 400Hz+1200Hz, 200ms ON
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int  TONE_PROP_PROMPT = 27;
    /**
     * Proprietary tone, general double beep: twice 400Hz+1200Hz, 35ms ON, 200ms OFF, 35ms ON
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_PROP_BEEP2 = 28;
    /**
     * Call supervisory tone (IS-95), intercept tone: alternating 440 Hz and 620 Hz tones,
     * each on for 250 ms
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_SUP_INTERCEPT = 29;
    /**
     * Call supervisory tone (IS-95), abbreviated intercept: intercept tone limited to 4 seconds
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_SUP_INTERCEPT_ABBREV = 30;
    /**
     * Call supervisory tone (IS-95), abbreviated congestion: congestion tone limited to 4 seconds
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_SUP_CONGESTION_ABBREV = 31;
    /**
     * Call supervisory tone (IS-95), confirm tone: a 350 Hz tone added to a 440 Hz tone
     * repeated 3 times in a 100 ms on, 100 ms off cycle
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_SUP_CONFIRM = 32;
    /**
     * Call supervisory tone (IS-95), pip tone: four bursts of 480 Hz tone (0.1 s on, 0.1 s off).
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_SUP_PIP = 33;
    /**
     *  CDMA Dial tone : 425Hz  continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_DIAL_TONE_LITE = 34;
    /**
     * CDMA USA Ringback: 440Hz+480Hz 2s ON, 4000 OFF ...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_NETWORK_USA_RINGBACK = 35;
    /**
     *  CDMA Intercept tone: 440Hz 250ms ON, 620Hz 250ms ON ...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_INTERCEPT = 36;
    /**
     * CDMA Abbr Intercept tone: 440Hz 250ms ON, 620Hz 250ms ON
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_ABBR_INTERCEPT = 37;
    /**
     * CDMA Reorder tone: 480Hz+620Hz 250ms ON, 250ms OFF...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_REORDER = 38;
    /**
     *
     * CDMA Abbr Reorder tone: 480Hz+620Hz 250ms ON, 250ms OFF repeated for 8 times
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_ABBR_REORDER = 39;
    /**
     * CDMA Network Busy tone: 480Hz+620Hz 500ms ON, 500ms OFF continuous
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_NETWORK_BUSY = 40;
    /**
     * CDMA Confirm tone: 350Hz+440Hz 100ms ON, 100ms OFF repeated for 3 times
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_CONFIRM = 41;
    /**
     *
     * CDMA answer tone: silent tone - defintion Frequency 0, 0ms ON, 0ms OFF
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_ANSWER = 42;
    /**
     *
     * CDMA Network Callwaiting tone: 440Hz 300ms ON
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_NETWORK_CALLWAITING = 43;
    /**
     * CDMA PIP tone: 480Hz 100ms ON, 100ms OFF repeated for 4 times
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_PIP = 44;
    /**
     *  ISDN Call Signal Normal tone: {2091Hz 32ms ON, 2556 64ms ON} 20 times,
     *  2091 32ms ON, 2556 48ms ON, 4s OFF
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_CALL_SIGNAL_ISDN_NORMAL = 45;
    /**
     *  ISDN Call Signal Intergroup tone: {2091Hz 32ms ON, 2556 64ms ON} 8 times,
     * 2091Hz 32ms ON, 400ms OFF, {2091Hz 32ms ON, 2556Hz 64ms ON} times,
     * 2091Hz 32ms ON, 4s OFF.
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_CALL_SIGNAL_ISDN_INTERGROUP = 46;
    /**
     * ISDN Call Signal SP PRI tone:{2091Hz 32ms ON, 2556 64ms ON} 4 times
     * 2091Hz 16ms ON, 200ms OFF, {2091Hz 32ms ON, 2556Hz 64ms ON} 4 times,
     * 2091Hz 16ms ON, 200ms OFF
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_CALL_SIGNAL_ISDN_SP_PRI = 47;
    /**
     * ISDN Call sign PAT3 tone: silent tone
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_CALL_SIGNAL_ISDN_PAT3 = 48;
    /**
     * ISDN Ping Ring tone: {2091Hz 32ms ON, 2556Hz 64ms ON} 5 times
     * 2091Hz 20ms ON
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_CALL_SIGNAL_ISDN_PING_RING = 49;
    /**
     *
     * ISDN Pat5 tone: silent tone
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_CALL_SIGNAL_ISDN_PAT5 = 50;
    /**
     *
     * ISDN Pat6 tone: silent tone
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_CALL_SIGNAL_ISDN_PAT6 = 51;
    /**
     * ISDN Pat7 tone: silent tone
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_CALL_SIGNAL_ISDN_PAT7 = 52;
    /**
     * TONE_CDMA_HIGH_L tone: {3700Hz 25ms, 4000Hz 25ms} 40 times
     * 4000ms OFF, Repeat ....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_HIGH_L = 53;
    /**
     * TONE_CDMA_MED_L tone: {2600Hz 25ms, 2900Hz 25ms} 40 times
     * 4000ms OFF, Repeat ....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_MED_L = 54;
    /**
     * TONE_CDMA_LOW_L tone: {1300Hz 25ms, 1450Hz 25ms} 40 times,
     * 4000ms OFF, Repeat ....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_LOW_L = 55;
    /**
     * CDMA HIGH SS tone: {3700Hz 25ms, 4000Hz 25ms} repeat 16 times,
     * 400ms OFF, repeat ....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_HIGH_SS = 56;
    /**
     * CDMA MED SS tone: {2600Hz 25ms, 2900Hz 25ms} repeat 16 times,
     * 400ms OFF, repeat ....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_MED_SS = 57;
    /**
     * CDMA LOW SS tone: {1300z 25ms, 1450Hz 25ms} repeat 16 times,
     * 400ms OFF, repeat ....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_LOW_SS = 58;
    /**
     * CDMA HIGH SSL tone: {3700Hz 25ms, 4000Hz 25ms} 8 times,
     * 200ms OFF, {3700Hz 25ms, 4000Hz 25ms} repeat 8 times,
     * 200ms OFF, {3700Hz 25ms, 4000Hz 25ms} repeat 16 times,
     * 4000ms OFF, repeat ...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_HIGH_SSL = 59;
    /**
     * CDMA MED SSL tone: {2600Hz 25ms, 2900Hz 25ms} 8 times,
     * 200ms OFF, {2600Hz 25ms, 2900Hz 25ms} repeat 8 times,
     * 200ms OFF, {2600Hz 25ms, 2900Hz 25ms} repeat 16 times,
     * 4000ms OFF, repeat ...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_MED_SSL = 60;
    /**
     * CDMA LOW SSL tone: {1300Hz 25ms, 1450Hz 25ms} 8 times,
     * 200ms OFF, {1300Hz 25ms, 1450Hz 25ms} repeat 8 times,
     * 200ms OFF, {1300Hz 25ms, 1450Hz 25ms} repeat 16 times,
     * 4000ms OFF, repeat ...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_LOW_SSL = 61;
    /**
     * CDMA HIGH SS2 tone: {3700Hz 25ms, 4000Hz 25ms} 20 times,
     * 1000ms OFF, {3700Hz 25ms, 4000Hz 25ms} 20 times,
     * 3000ms OFF, repeat ....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_HIGH_SS_2 = 62;
    /**
     * CDMA MED SS2 tone: {2600Hz 25ms, 2900Hz 25ms} 20 times,
     * 1000ms OFF, {2600Hz 25ms, 2900Hz 25ms} 20 times,
     * 3000ms OFF, repeat ....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_MED_SS_2 = 63;
    /**
     * CDMA LOW SS2 tone: {1300Hz 25ms, 1450Hz 25ms} 20 times,
     * 1000ms OFF, {1300Hz 25ms, 1450Hz 25ms} 20 times,
     * 3000ms OFF, repeat ....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_LOW_SS_2 = 64;
    /**
     *  CDMA HIGH SLS tone: {3700Hz 25ms, 4000Hz 25ms} 10 times,
     *  500ms OFF, {3700Hz 25ms, 4000Hz 25ms} 20 times, 500ms OFF,
     *  {3700Hz 25ms, 4000Hz 25ms} 10 times, 3000ms OFF, REPEAT
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_HIGH_SLS = 65;
    /**
     *  CDMA MED  SLS tone: {2600Hz 25ms, 2900Hz 25ms} 10 times,
     *  500ms OFF, {2600Hz 25ms, 2900Hz 25ms} 20 times, 500ms OFF,
     *  {2600Hz 25ms, 2900Hz 25ms} 10 times, 3000ms OFF, REPEAT
     *
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_MED_SLS = 66;
    /**
     *  CDMA LOW SLS tone: {1300Hz 25ms, 1450Hz 25ms} 10 times,
     *  500ms OFF, {1300Hz 25ms, 1450Hz 25ms} 20 times, 500ms OFF,
     *  {1300Hz 25ms, 1450Hz 25ms} 10 times, 3000ms OFF, REPEAT
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_LOW_SLS = 67;
    /**
     *  CDMA HIGH S X4 tone: {3700Hz 25ms, 4000Hz 25ms} 10 times,
     *  500ms OFF, {3700Hz 25ms, 4000Hz 25ms} 10 times, 500ms OFF,
     *  {3700Hz 25ms, 4000Hz 25ms} 10 times, 500ms OFF,
     *  {3700Hz 25ms, 4000Hz 25ms} 10 times, 2500ms OFF, REPEAT....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_HIGH_S_X4 = 68;
    /**
     *  CDMA MED S X4 tone: {2600Hz 25ms, 2900Hz 25ms} 10 times,
     *  500ms OFF, {2600Hz 25ms, 2900Hz 25ms} 10 times, 500ms OFF,
     *  {2600Hz 25ms, 2900Hz 25ms} 10 times, 500ms OFF,
     *  {2600Hz 25ms, 2900Hz 25ms} 10 times, 2500ms OFF, REPEAT....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_MED_S_X4 = 69;
    /**
     *  CDMA LOW  S X4 tone: {2600Hz 25ms, 2900Hz 25ms} 10 times,
     *  500ms OFF, {2600Hz 25ms, 2900Hz 25ms} 10 times, 500ms OFF,
     *  {2600Hz 25ms, 2900Hz 25ms} 10 times, 500ms OFF,
     *  {2600Hz 25ms, 2900Hz 25ms} 10 times, 2500ms OFF, REPEAT....
     *
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_LOW_S_X4 = 70;
    /**
     * CDMA HIGH PBX L: {3700Hz 25ms, 4000Hz 25ms}20 times,
     * 2000ms OFF,  REPEAT....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_HIGH_PBX_L = 71;
    /**
     *  CDMA MED PBX L: {2600Hz 25ms, 2900Hz 25ms}20 times,
     * 2000ms OFF,  REPEAT....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_MED_PBX_L = 72;
    /**
     * CDMA LOW PBX L: {1300Hz 25ms,1450Hz 25ms}20 times,
     * 2000ms OFF,  REPEAT....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_LOW_PBX_L = 73;
    /**
     * CDMA HIGH PBX SS tone: {3700Hz 25ms, 4000Hz 25ms} 8 times
     * 200 ms OFF, {3700Hz 25ms 4000Hz 25ms}8 times,
     * 2000ms OFF, REPEAT....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_HIGH_PBX_SS = 74;
    /**
     * CDMA MED PBX SS tone: {2600Hz 25ms, 2900Hz 25ms} 8 times
     * 200 ms OFF, {2600Hz 25ms 2900Hz 25ms}8 times,
     * 2000ms OFF, REPEAT....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_MED_PBX_SS = 75;
    /**
     * CDMA LOW PBX SS tone: {1300Hz 25ms, 1450Hz 25ms} 8 times
     * 200 ms OFF, {1300Hz 25ms 1450Hz 25ms}8 times,
     * 2000ms OFF, REPEAT....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_LOW_PBX_SS = 76;
    /**
     * CDMA HIGH PBX SSL tone:{3700Hz 25ms, 4000Hz 25ms} 8 times
     * 200ms OFF, {3700Hz 25ms, 4000Hz 25ms} 8 times, 200ms OFF,
     * {3700Hz 25ms, 4000Hz 25ms} 16 times, 1000ms OFF, REPEAT....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_HIGH_PBX_SSL = 77;
    /**
     * CDMA MED PBX SSL tone:{2600Hz 25ms, 2900Hz 25ms} 8 times
     * 200ms OFF, {2600Hz 25ms, 2900Hz 25ms} 8 times, 200ms OFF,
     * {2600Hz 25ms, 2900Hz 25ms} 16 times, 1000ms OFF, REPEAT....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_MED_PBX_SSL = 78;
    /**
     * CDMA LOW PBX SSL tone:{1300Hz 25ms, 1450Hz 25ms} 8 times
     * 200ms OFF, {1300Hz 25ms, 1450Hz 25ms} 8 times, 200ms OFF,
     * {1300Hz 25ms, 1450Hz 25ms} 16 times, 1000ms OFF, REPEAT....
     *
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_LOW_PBX_SSL = 79;
    /**
     * CDMA HIGH PBX SSL tone:{3700Hz 25ms, 4000Hz 25ms} 8 times
     * 200ms OFF, {3700Hz 25ms, 4000Hz 25ms} 16 times, 200ms OFF,
     * {3700Hz 25ms, 4000Hz 25ms} 8 times, 1000ms OFF, REPEAT....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_HIGH_PBX_SLS = 80;
    /**
     * CDMA HIGH PBX SLS tone:{2600Hz 25ms, 2900Hz 25ms} 8 times
     * 200ms OFF, {2600Hz 25ms, 2900Hz 25ms} 16 times, 200ms OFF,
     * {2600Hz 25ms, 2900Hz 25ms} 8 times, 1000ms OFF, REPEAT....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_MED_PBX_SLS = 81;
    /**
     * CDMA HIGH PBX SLS tone:{1300Hz 25ms, 1450Hz 25ms} 8 times
     * 200ms OFF, {1300Hz 25ms, 1450Hz 25ms} 16 times, 200ms OFF,
     * {1300Hz 25ms, 1450Hz 25ms} 8 times, 1000ms OFF, REPEAT....
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_LOW_PBX_SLS = 82;
    /**
     * CDMA HIGH PBX X S4 tone: {3700Hz 25ms 4000Hz 25ms} 8 times,
     * 200ms OFF, {3700Hz 25ms 4000Hz 25ms} 8 times, 200ms OFF,
     * {3700Hz 25ms 4000Hz 25ms} 8 times, 200ms OFF,
     * {3700Hz 25ms 4000Hz 25ms} 8 times, 800ms OFF, REPEAT...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_HIGH_PBX_S_X4 = 83;
    /**
     * CDMA MED PBX X S4 tone: {2600Hz 25ms 2900Hz 25ms} 8 times,
     * 200ms OFF, {2600Hz 25ms 2900Hz 25ms} 8 times, 200ms OFF,
     * {2600Hz 25ms 2900Hz 25ms} 8 times, 200ms OFF,
     * {2600Hz 25ms 2900Hz 25ms} 8 times, 800ms OFF, REPEAT...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_MED_PBX_S_X4 = 84;
    /**
     * CDMA LOW PBX X S4 tone: {1300Hz 25ms 1450Hz 25ms} 8 times,
     * 200ms OFF, {1300Hz 25ms 1450Hz 25ms} 8 times, 200ms OFF,
     * {1300Hz 25ms 1450Hz 25ms} 8 times, 200ms OFF,
     * {1300Hz 25ms 1450Hz 25ms} 8 times, 800ms OFF, REPEAT...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_LOW_PBX_S_X4 = 85;
    /**
     * CDMA Alert Network Lite tone: 1109Hz 62ms ON, 784Hz 62ms ON, 740Hz 62ms ON
     * 622Hz 62ms ON, 1109Hz 62ms ON
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int    TONE_CDMA_ALERT_NETWORK_LITE = 86;
    /**
     * CDMA Alert Auto Redial tone: {1245Hz 62ms ON, 659Hz 62ms ON} 3 times,
     * 1245 62ms ON
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int    TONE_CDMA_ALERT_AUTOREDIAL_LITE = 87;
    /**
     * CDMA One Min Beep tone: 1150Hz+770Hz 400ms ON
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int    TONE_CDMA_ONE_MIN_BEEP = 88;
    /**
     *
     * CDMA KEYPAD Volume key lite tone: 941Hz+1477Hz 120ms ON
     * @see #ToneGenerator(int, int)
     */
    public static final int    TONE_CDMA_KEYPAD_VOLUME_KEY_LITE = 89;
    /**
     * CDMA PRESSHOLDKEY LITE tone: 587Hz 375ms ON, 1175Hz 125ms ON
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int    TONE_CDMA_PRESSHOLDKEY_LITE = 90;
    /**
     * CDMA ALERT INCALL LITE tone: 587Hz 62ms, 784 62ms, 831Hz 62ms,
     * 784Hz 62ms, 1109 62ms, 784Hz 62ms, 831Hz 62ms, 784Hz 62ms
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int    TONE_CDMA_ALERT_INCALL_LITE = 91;
    /**
     * CDMA EMERGENCY RINGBACK tone: {941Hz 125ms ON, 10ms OFF} 3times
     * 4990ms OFF, REPEAT...
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int    TONE_CDMA_EMERGENCY_RINGBACK = 92;
    /**
     * CDMA ALERT CALL GUARD tone: {1319Hz 125ms ON, 125ms OFF} 3 times
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int    TONE_CDMA_ALERT_CALL_GUARD = 93;
    /**
     * CDMA SOFT ERROR LITE  tone: 1047Hz 125ms ON, 370Hz 125ms
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int    TONE_CDMA_SOFT_ERROR_LITE = 94;
    /**
     * CDMA CALLDROP LITE tone: 1480Hz 125ms, 1397Hz 125ms, 784Hz 125ms
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int    TONE_CDMA_CALLDROP_LITE = 95;
    /**
     * CDMA_NETWORK_BUSY_ONE_SHOT tone: 425Hz 500ms ON, 500ms OFF.
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int    TONE_CDMA_NETWORK_BUSY_ONE_SHOT = 96;
    /**
     * CDMA_ABBR_ALERT tone: 1150Hz+770Hz 400ms ON
     * @see #ToneGenerator(int, int)
     */
    public static final int    TONE_CDMA_ABBR_ALERT = 97;
    /**
     * CDMA_SIGNAL_OFF - silent tone
     *
     * @see #ToneGenerator(int, int)
     */
    public static final int TONE_CDMA_SIGNAL_OFF = 98;

    /** Maximum volume, for use with {@link #ToneGenerator(int,int)} */
    public static final int MAX_VOLUME = 100;
    /** Minimum volume setting, for use with {@link #ToneGenerator(int,int)} */
    public static final int MIN_VOLUME = 0;


    /**
     * ToneGenerator class contructor specifying output stream type and volume.
     *
     * @param streamType The streame type used for tone playback (e.g. STREAM_MUSIC).
     * @param volume     The volume of the tone, given in percentage of maximum volume (from 0-100).
     *
     */
    public ToneGenerator(int streamType, int volume) {
        native_setup(streamType, volume, "");
    }

    /**
     * This method starts the playback of a tone of the specified type.
     * only one tone can play at a time: if a tone is playing while this method is called,
     * this tone is stopped and replaced by the one requested.
     * @param toneType   The type of tone generated chosen from the following list
     * @return true if the tone successfully started, false otherwise
     */
    public boolean startTone(int toneType) {
        return startTone(toneType, -1);
    }

    // ------------------------------------------------------------------ the native ToneGenerator (ToneGenerator.cpp),
    // its tones written into a streaming AudioTrack by a thread of its own

    /**
     * This method starts the playback of a tone of the specified type for the specified duration.
     * @param toneType   The type of tone generated
     * @param durationMs The tone duration in milliseconds. If the tone is limited in time by definition,
     * the actual duration will be the minimum of durationMs and the defined tone duration. Setting durationMs to -1,
     * is equivalent to calling {@link #startTone(int)}.
     */
    public boolean startTone(int toneType, int durationMs) {
        synchronized (mLock) {
            check();
            if (toneType < 0 || toneType >= NUM_TONES) return false;
            toneType = toneForRegion(toneType);
            if (toneType == TONE_CDMA_SIGNAL_OFF) return true;
            if (mState == STATE_IDLE && !initTrack()) return false;
            mNewTone = TONES[toneType];
            mDurationMs = durationMs;
            if (mState == STATE_STOPPED && !await(STATE_STOPPED)) { mState = STATE_IDLE; return false; }
            if (mState == STATE_INIT) {
                if (!prepareWave()) { mState = STATE_IDLE; return false; }
                mState = STATE_STARTING;
                mStartTime = System.nanoTime();
                mLock.notifyAll();
                try { mTrack.play(); } catch (IllegalStateException e) { mState = STATE_IDLE; return false; }
                startThread();
                if (mState == STATE_STARTING && !await(STATE_STARTING)) { mState = STATE_IDLE; return false; }
                return true;
            }
            // a tone plays: the generator stops it and starts this one
            mState = STATE_RESTARTING;
            mStartTime = 0;
            if (!await(STATE_RESTARTING)) { mState = STATE_IDLE; return false; }
            return mState != STATE_IDLE;
        }
    }

    /** This method stops the tone currently playing playback. */
    public void stopTone() {
        synchronized (mLock) {
            check();
            if (mState == STATE_IDLE || mState == STATE_INIT) return;
            if (mState == STATE_PLAYING || mState == STATE_STARTING || mState == STATE_RESTARTING) {
                if (mStartTime != 0) {
                    // the samples already played (a tone of at least that long: the end of its waves fades out)
                    long ms = (System.nanoTime() - mStartTime) / 1000000;
                    mMaxSmp = Math.min(INF - 1, ms * mSamplingRate / 1000);
                } else mState = STATE_STOPPING;
            }
            long until = System.currentTimeMillis() + 3000;
            while (mState != STATE_INIT && mState != STATE_IDLE) {
                long left = until - System.currentTimeMillis();
                if (left <= 0) { mState = STATE_IDLE; try { mTrack.stop(); } catch (IllegalStateException e) { } break; }
                try { mLock.wait(left); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
            }
            mWaves.clear();
        }
    }

    /**
     * Releases resources associated with this ToneGenerator object. It is good
     * practice to call this method when you're done using the ToneGenerator.
     */
    public void release() {
        AudioTrack t;
        synchronized (mLock) {
            if (mReleased) return;
            mReleased = true;
            mState = STATE_IDLE;
            mLock.notifyAll();
            t = mTrack;
            mTrack = null;
        }
        if (t != null) t.release();
    }

    private void native_setup(int streamType, int volume, String opPackageName) {
        mStreamType = streamType;
        // AudioSystem::linearToLog: half a decibel a step below 100
        mVolume = volume <= 0 ? 0f : (float) Math.exp((100 - volume) * (-0.5f * 2.302585093f / 20.0f));
        mSamplingRate = AudioTrack.getNativeOutputSampleRate(streamType);
        mProcessSize = mSamplingRate * 20 / 1000;
        String country = "";
        try {
            android.telephony.TelephonyManager tm = (android.telephony.TelephonyManager) a2w.ActivityThread.baseContext().getSystemService(android.content.Context.TELEPHONY_SERVICE);
            if (tm != null) country = tm.getNetworkCountryIso();
        } catch (RuntimeException e) { }
        if (country == null || country.isEmpty()) country = java.util.Locale.getDefault().getCountry().toLowerCase(java.util.Locale.ROOT);
        String[] regions = {"us", "jp", "gb", "au", "sg", "hk", "ie", "in", "tw", "nz", "my"};
        mRegion = -1;
        for (int i = 0; i < regions.length && mRegion < 0; i++) if (country.contains(regions[i]) || (i == 0 && country.contains("ca"))) mRegion = i;
        if (!initTrack()) throw new RuntimeException("Init failed");
    }

    private void native_finalize() { release(); }

    /**
     * Returns the audio session ID.
     *
     * @return the ID of the audio session this ToneGenerator belongs to or 0 if an error
     * occured.
     */
    public final int getAudioSessionId() {
        synchronized (mLock) {
            check();
            return mTrack == null ? 0 : mTrack.getAudioSessionId();
        }
    }

    @Override
    protected void finalize() { native_finalize(); }

    private static final int NUM_TONES = 131;
    private static final int FIRST_SUP_TONE = TONE_SUP_DIAL, LAST_SUP_TONE = TONE_SUP_RINGTONE;
    private static final long INF = 0xFFFFFFFFL;
    private static final float TONEGEN_GAIN = 0.9f;
    private static final int STATE_IDLE = 0, STATE_INIT = 1, STATE_STARTING = 2, STATE_PLAYING = 3, STATE_STOPPING = 4,
            STATE_STOPPED = 5, STATE_RESTARTING = 6;
    private static final int WAVEGEN_START = 0, WAVEGEN_CONT = 1, WAVEGEN_STOP = 2;

    private final Object mLock = new Object();
    private int mStreamType, mSamplingRate, mProcessSize, mRegion;
    private float mVolume;
    private AudioTrack mTrack;
    private Thread mThread;
    private boolean mReleased;
    private int mState = STATE_IDLE;
    private int[] mTone, mNewTone;
    private int mDurationMs;
    private long mStartTime, mMaxSmp, mTotalSmp, mNextSegSmp;
    private int mCurSegment, mCurCount, mLoopCounter;
    /** each segment's offset in its descriptor */
    private int[] mSegs;
    private final java.util.HashMap<Integer, Wave> mWaves = new java.util.HashMap<>();

    private void check() { if (mReleased) throw new RuntimeException("Method called after release()"); }

    /** waits up to three seconds while the state stays as it is (the generator moves it on) */
    private boolean await(int state) {
        long until = System.currentTimeMillis() + 3000;
        while (mState == state) {
            long left = until - System.currentTimeMillis();
            if (left <= 0) return false;
            try { mLock.wait(left); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return false; }
        }
        return true;
    }

    private int toneForRegion(int toneType) {
        if (mRegion < 0 || toneType < FIRST_SUP_TONE || toneType > LAST_SUP_TONE) return toneType;
        return REGION_TONES[mRegion][toneType - FIRST_SUP_TONE];
    }

    private boolean initTrack() {
        if (mTrack != null) { mState = STATE_INIT; return true; }
        try {
            int stream = mStreamType == AudioManager.STREAM_VOICE_CALL ? AudioManager.STREAM_DTMF : mStreamType;
            AudioAttributes attr = new AudioAttributes.Builder().setLegacyStreamType(stream).setFlags(AudioAttributes.FLAG_LOW_LATENCY).build();
            AudioFormat fmt = new AudioFormat.Builder().setSampleRate(mSamplingRate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
            int size = Math.max(AudioTrack.getMinBufferSize(mSamplingRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT), mProcessSize * 2 * 2);
            mTrack = new AudioTrack(attr, fmt, size, AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE);
            mTrack.setVolume(mVolume);
        } catch (RuntimeException e) {
            mTrack = null;
            return false;
        }
        mState = STATE_INIT;
        return true;
    }

    private void startThread() {
        if (mThread != null) return;
        mThread = new Thread(this::generate, "ToneGenerator");
        mThread.start();
    }

    /** the track's callback thread: tone buffers while a tone plays, then the track stops */
    private void generate() {
        short[] buf = new short[mProcessSize * 2];
        while (true) {
            AudioTrack track;
            int n;
            synchronized (mLock) {
                while (!mReleased && (mState == STATE_INIT || mState == STATE_IDLE)) {
                    try { mLock.wait(); } catch (InterruptedException e) { mThread = null; return; }
                }
                if (mReleased) { mThread = null; return; }
                track = mTrack;
                n = onMoreData(buf);
            }
            if (n > 0) track.write(buf, 0, n);
        }
    }

    /** ToneGenerator::onMoreData: the next buffer's samples (fewer once the tone ends) */
    private int onMoreData(short[] out) {
        java.util.Arrays.fill(out, (short) 0);
        int numSmp = out.length, pos = 0, written = out.length;
        while (numSmp > 0) {
            int reqSmp = numSmp < mProcessSize * 2 ? numSmp : mProcessSize;
            int genSmp;
            int waveCmd = WAVEGEN_CONT;
            boolean signal = false;
            mTotalSmp += reqSmp;
            boolean skip = false;
            switch (mState) {
                case STATE_PLAYING: waveCmd = WAVEGEN_CONT; break;
                case STATE_STARTING: waveCmd = WAVEGEN_START; break;
                case STATE_STOPPING: case STATE_RESTARTING: waveCmd = WAVEGEN_STOP; mNextSegSmp = INF; break;
                default: skip = true;
            }
            if (!skip) {
                int seg = mSegs[mCurSegment];
                if (duration(mCurSegment) == 0 || mTotalSmp > mMaxSmp) {
                    if (mState == STATE_PLAYING) mState = STATE_STOPPING;
                    if (duration(mCurSegment) == 0) skip = true;
                    else { waveCmd = WAVEGEN_STOP; mNextSegSmp = INF; }
                }
                if (!skip) {
                    if (mTotalSmp > mNextSegSmp && mNextSegSmp != INF) {
                        genSmp = reqSmp;
                        // the segment's waves end, the next segment (or loop, or repeat) begins
                        if (waves(mCurSegment) > 0) generate(out, pos, genSmp, mCurSegment, WAVEGEN_STOP);
                        int loopCnt = mTone[seg + 1];
                        if (loopCnt != 0) {
                            if (mLoopCounter < loopCnt) { mCurSegment = mTone[seg + 2]; ++mLoopCounter; }
                            else { mLoopCounter = 0; mCurSegment++; }
                        } else mCurSegment++;
                        waveCmd = WAVEGEN_CONT;
                        if (duration(mCurSegment) == 0) {
                            int repeatCnt = mTone[0];
                            if (repeatCnt == -1 || ++mCurCount <= repeatCnt) {
                                mCurSegment = mTone[1];
                                if (waves(mTone[1]) > 0) waveCmd = WAVEGEN_START;
                            } else genSmp = 0;
                        } else {
                            if (waves(mCurSegment) > 0) waveCmd = WAVEGEN_START;
                            else genSmp = 0;
                        }
                        // (after the stopping wave's samples, the new segment's start from the same position)
                        if (waveCmd == WAVEGEN_START) genSmp = reqSmp;
                        long d = duration(mCurSegment);
                        long res = mNextSegSmp + (d == -1 ? INF : d * mSamplingRate / 1000);
                        mNextSegSmp = Math.min(INF, res);
                    } else {
                        genSmp = waves(mCurSegment) == 0 ? 0 : reqSmp;
                    }
                    if (genSmp > 0) generate(out, pos, genSmp, mCurSegment, waveCmd);
                    numSmp -= reqSmp;
                    pos += reqSmp;
                }
            }
            switch (mState) {
                case STATE_RESTARTING:
                    if (prepareWave()) { mState = STATE_STARTING; mStartTime = System.nanoTime(); }
                    else { mState = STATE_IDLE; try { mTrack.stop(); } catch (IllegalStateException e) { } numSmp = 0; }
                    signal = true;
                    break;
                case STATE_STOPPING:
                    mState = STATE_STOPPED;
                    numSmp = 0;
                    break;
                case STATE_STOPPED:
                    mState = STATE_INIT;
                    try { mTrack.stop(); } catch (IllegalStateException e) { }
                    numSmp = 0;
                    written = 0;
                    signal = true;
                    break;
                case STATE_STARTING:
                    mState = STATE_PLAYING;
                    signal = true;
                    break;
                case STATE_PLAYING:
                    break;
                default:
                    numSmp = 0;
                    written = 0;
            }
            if (signal) mLock.notifyAll();
        }
        // (the whole buffer, its end silent, until the track stops)
        return written;
    }

    private long duration(int segment) { return mTone[mSegs[segment]]; }
    private int waves(int segment) { return mTone[mSegs[segment] + 3]; }
    private void generate(short[] out, int pos, int count, int segment, int cmd) {
        int s = mSegs[segment];
        for (int i = 0; i < mTone[s + 3]; i++) mWaves.get(mTone[s + 4 + i]).samples(out, pos, count, cmd);
    }

    /** ToneGenerator::prepareWave: the tone's segments and one wave generator per frequency */
    private boolean prepareWave() {
        if (mNewTone == null) return false;
        mWaves.clear();
        mTone = mNewTone;
        mMaxSmp = mDurationMs < 0 ? INF : Math.min(INF - 1, (long) mDurationMs * mSamplingRate / 1000);
        int n = mTone[2];
        mSegs = new int[n];
        for (int i = 0, o = 3; i < n; i++) { mSegs[i] = o; o += 4 + mTone[o + 3]; }
        for (int i = 0; i < n && duration(i) != 0; i++) {
            int waves = waves(i);
            for (int k = 0; k < waves; k++) {
                int f = mTone[mSegs[i] + 4 + k];
                if (!mWaves.containsKey(f)) mWaves.put(f, new Wave(mSamplingRate, f, TONEGEN_GAIN / (waves + 1)));
            }
        }
        mTotalSmp = 0;
        mCurSegment = 0;
        mCurCount = 0;
        mLoopCounter = 0;
        mNextSegSmp = duration(0) == -1 ? INF : Math.min(INF - 1, duration(0) * mSamplingRate / 1000);
        return true;
    }

    /** ToneGenerator::WaveGenerator: a sine by the recurrence of the second order, in fixed point */
    private static final class Wave {
        static final int GEN_AMP = 32000;
        final short mS2_0, mA1_Q14, mAmplitude_Q15;
        long mS1, mS2;
        Wave(int samplingRate, int frequency, float volume) {
            double fDivFs = frequency / (double) samplingRate;
            mS2_0 = (short) (-(float) GEN_AMP * Math.sin(2 * Math.PI * fDivFs));
            mS1 = 0;
            mS2 = mS2_0;
            int amp = (int) (32767. * 32767. * volume / GEN_AMP);
            mAmplitude_Q15 = (short) Math.min(amp, 32500);
            double d0 = 32768.0 * Math.cos(2 * Math.PI * fDivFs);
            mA1_Q14 = (short) Math.min(d0, 32767);
        }
        void samples(short[] out, int pos, int count, int command) {
            long s1, s2;
            if (command == WAVEGEN_START) { s1 = 0; s2 = mS2_0; } else { s1 = mS1; s2 = mS2; }
            long a1 = mA1_Q14, amplitude = mAmplitude_Q15;
            if (command == WAVEGEN_STOP) {
                // the amplitude falls to zero over the samples
                amplitude <<= 16;
                if (count == 0) return;
                long dec = amplitude / count;
                while (count-- > 0) {
                    long sample = ((a1 * s1) >> 14) - s2;
                    s2 = s1; s1 = sample;
                    sample = ((amplitude >> 16) * sample) >> 15;
                    out[pos] = (short) (out[pos] + (short) sample);
                    pos++;
                    amplitude -= dec;
                }
            } else {
                while (count-- > 0) {
                    long sample = ((a1 * s1) >> 14) - s2;
                    s2 = s1; s1 = sample;
                    sample = (amplitude * sample) >> 15;
                    out[pos] = (short) (out[pos] + (short) sample);
                    pos++;
                }
            }
            mS1 = s1;
            mS2 = s2;
        }
    }

  // the tone descriptors (ToneGenerator.cpp's sToneDescriptors): repeat count (-1 endless), repeat segment, segment count,
  // then per segment its duration (-1 endless), loop count, loop index, wave count and the waves' frequencies
  static final int[][] TONES = {
    {-1, 0, 2, -1, 0, 0, 2, 1336, 941, 0, 0, 0, 0}, // TONE_DTMF_0
    {-1, 0, 2, -1, 0, 0, 2, 1209, 697, 0, 0, 0, 0}, // TONE_DTMF_1
    {-1, 0, 2, -1, 0, 0, 2, 1336, 697, 0, 0, 0, 0}, // TONE_DTMF_2
    {-1, 0, 2, -1, 0, 0, 2, 1477, 697, 0, 0, 0, 0}, // TONE_DTMF_3
    {-1, 0, 2, -1, 0, 0, 2, 1209, 770, 0, 0, 0, 0}, // TONE_DTMF_4
    {-1, 0, 2, -1, 0, 0, 2, 1336, 770, 0, 0, 0, 0}, // TONE_DTMF_5
    {-1, 0, 2, -1, 0, 0, 2, 1477, 770, 0, 0, 0, 0}, // TONE_DTMF_6
    {-1, 0, 2, -1, 0, 0, 2, 1209, 852, 0, 0, 0, 0}, // TONE_DTMF_7
    {-1, 0, 2, -1, 0, 0, 2, 1336, 852, 0, 0, 0, 0}, // TONE_DTMF_8
    {-1, 0, 2, -1, 0, 0, 2, 1477, 852, 0, 0, 0, 0}, // TONE_DTMF_9
    {-1, 0, 2, -1, 0, 0, 2, 1209, 941, 0, 0, 0, 0}, // TONE_DTMF_S
    {-1, 0, 2, -1, 0, 0, 2, 1477, 941, 0, 0, 0, 0}, // TONE_DTMF_P
    {-1, 0, 2, -1, 0, 0, 2, 1633, 697, 0, 0, 0, 0}, // TONE_DTMF_A
    {-1, 0, 2, -1, 0, 0, 2, 1633, 770, 0, 0, 0, 0}, // TONE_DTMF_B
    {-1, 0, 2, -1, 0, 0, 2, 1633, 852, 0, 0, 0, 0}, // TONE_DTMF_C
    {-1, 0, 2, -1, 0, 0, 2, 1633, 941, 0, 0, 0, 0}, // TONE_DTMF_D
    {-1, 0, 2, -1, 0, 0, 1, 425, 0, 0, 0, 0}, // TONE_SUP_DIAL
    {-1, 0, 3, 500, 0, 0, 1, 425, 500, 0, 0, 0, 0, 0, 0, 0}, // TONE_SUP_BUSY
    {-1, 0, 3, 200, 0, 0, 1, 425, 200, 0, 0, 0, 0, 0, 0, 0}, // TONE_SUP_CONGESTION
    {0, 0, 2, 200, 0, 0, 1, 425, 0, 0, 0, 0}, // TONE_SUP_RADIO_ACK
    {2, 0, 3, 200, 0, 0, 1, 425, 200, 0, 0, 0, 0, 0, 0, 0}, // TONE_SUP_RADIO_NOTAVAIL
    {-1, 0, 3, 330, 0, 0, 3, 950, 1400, 1800, 1000, 0, 0, 0, 0, 0, 0, 0}, // TONE_SUP_ERROR
    {-1, 0, 5, 200, 0, 0, 1, 425, 600, 0, 0, 0, 200, 0, 0, 1, 425, 3000, 0, 0, 0, 0, 0, 0, 0}, // TONE_SUP_CALL_WAITING
    {-1, 0, 3, 1000, 0, 0, 1, 425, 4000, 0, 0, 0, 0, 0, 0, 0}, // TONE_SUP_RINGTONE
    {0, 0, 2, 40, 0, 0, 2, 400, 1200, 0, 0, 0, 0}, // TONE_PROP_BEEP
    {1, 0, 3, 100, 0, 0, 1, 1200, 100, 0, 0, 0, 0, 0, 0, 0}, // TONE_PROP_ACK
    {0, 0, 2, 400, 0, 0, 3, 300, 400, 500, 0, 0, 0, 0}, // TONE_PROP_NACK
    {0, 0, 2, 200, 0, 0, 2, 400, 1200, 0, 0, 0, 0}, // TONE_PROP_PROMPT
    {0, 0, 4, 40, 0, 0, 2, 400, 1200, 200, 0, 0, 0, 40, 0, 0, 2, 400, 1200, 0, 0, 0, 0}, // TONE_PROP_BEEP2
    {-1, 0, 3, 250, 0, 0, 1, 440, 250, 0, 0, 1, 620, 0, 0, 0, 0}, // TONE_SUP_INTERCEPT
    {7, 0, 3, 250, 0, 0, 1, 440, 250, 0, 0, 1, 620, 0, 0, 0, 0}, // TONE_SUP_INTERCEPT_ABBREV
    {7, 0, 3, 250, 0, 0, 2, 480, 620, 250, 0, 0, 0, 0, 0, 0, 0}, // TONE_SUP_CONGESTION_ABBREV
    {2, 0, 3, 100, 0, 0, 2, 350, 440, 100, 0, 0, 0, 0, 0, 0, 0}, // TONE_SUP_CONFIRM
    {3, 0, 3, 100, 0, 0, 1, 480, 100, 0, 0, 0, 0, 0, 0, 0}, // TONE_SUP_PIP
    {-1, 0, 2, -1, 0, 0, 1, 425, 0, 0, 0, 0}, // TONE_CDMA_DIAL_TONE_LITE
    {-1, 0, 3, 2000, 0, 0, 2, 440, 480, 4000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_NETWORK_USA_RINGBACK
    {-1, 0, 3, 250, 0, 0, 1, 440, 250, 0, 0, 1, 620, 0, 0, 0, 0}, // TONE_CDMA_INTERCEPT
    {0, 0, 3, 250, 0, 0, 1, 440, 250, 0, 0, 1, 620, 0, 0, 0, 0}, // TONE_CDMA_ABBR_INTERCEPT
    {-1, 0, 3, 250, 0, 0, 2, 480, 620, 250, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_REORDER
    {7, 0, 3, 250, 0, 0, 2, 480, 620, 250, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_ABBR_REORDER
    {-1, 0, 3, 500, 0, 0, 2, 480, 620, 500, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_NETWORK_BUSY
    {2, 0, 3, 100, 0, 0, 2, 350, 440, 100, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_CONFIRM
    {0, 0, 2, 500, 0, 0, 2, 660, 1000, 0, 0, 0, 0}, // TONE_CDMA_ANSWER
    {0, 0, 2, 300, 0, 0, 1, 440, 0, 0, 0, 0}, // TONE_CDMA_NETWORK_CALLWAITING
    {3, 0, 3, 100, 0, 0, 1, 480, 100, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_PIP
    {0, 0, 6, 32, 0, 0, 1, 2091, 64, 19, 0, 1, 2556, 32, 0, 0, 1, 2091, 48, 0, 0, 1, 2556, 4000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_CALL_SIGNAL_ISDN_NORMAL
    {0, 0, 9, 32, 0, 0, 1, 2091, 64, 7, 0, 1, 2556, 32, 0, 0, 1, 2091, 400, 0, 0, 0, 32, 0, 0, 1, 2091, 64, 7, 4, 1, 2556, 32, 0, 0, 1, 2091, 4000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_CALL_SIGNAL_ISDN_INTERGROUP
    {0, 0, 9, 32, 0, 0, 1, 2091, 64, 3, 0, 1, 2556, 16, 0, 0, 1, 2091, 200, 0, 0, 0, 32, 0, 0, 1, 2091, 64, 3, 4, 1, 2556, 16, 0, 0, 1, 2091, 200, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_CALL_SIGNAL_ISDN_SP_PRI
    {0, 0, 1, 0, 0, 0, 0}, // TONE_CDMA_CALL_SIGNAL_ISDN_PAT3
    {0, 0, 4, 32, 0, 0, 1, 2091, 64, 4, 0, 1, 2556, 20, 0, 0, 1, 2091, 0, 0, 0, 0}, // TONE_CDMA_CALL_SIGNAL_ISDN_PING_RING
    {0, 0, 1, 0, 0, 0, 0}, // TONE_CDMA_CALL_SIGNAL_ISDN_PAT5
    {0, 0, 1, 0, 0, 0, 0}, // TONE_CDMA_CALL_SIGNAL_ISDN_PAT6
    {0, 0, 1, 0, 0, 0, 0}, // TONE_CDMA_CALL_SIGNAL_ISDN_PAT7
    {-1, 0, 4, 25, 0, 0, 1, 3700, 25, 39, 0, 1, 4000, 4000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_HIGH_L
    {-1, 0, 4, 25, 0, 0, 1, 2600, 25, 39, 0, 1, 2900, 4000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_MED_L
    {-1, 0, 4, 25, 0, 0, 1, 1300, 25, 39, 0, 1, 1450, 4000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_LOW_L
    {-1, 0, 4, 25, 0, 0, 1, 3700, 25, 15, 0, 1, 4000, 400, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_HIGH_SS
    {-1, 0, 4, 25, 0, 0, 1, 2600, 25, 15, 0, 1, 2900, 400, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_MED_SS
    {-1, 0, 4, 25, 0, 0, 1, 1300, 25, 15, 0, 1, 1450, 400, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_LOW_SS
    {-1, 0, 10, 25, 0, 0, 1, 3700, 25, 7, 0, 1, 4000, 200, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 7, 3, 1, 4000, 200, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 15, 6, 1, 4000, 4000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_HIGH_SSL
    {-1, 0, 10, 25, 0, 0, 1, 2600, 25, 7, 0, 1, 2900, 200, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 7, 3, 1, 2900, 200, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 15, 6, 1, 2900, 4000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_MED_SSL
    {-1, 0, 10, 25, 0, 0, 1, 1300, 25, 7, 0, 1, 1450, 200, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 7, 3, 1, 1450, 200, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 15, 6, 1, 1450, 4000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_LOW_SSL
    {-1, 0, 7, 25, 0, 0, 1, 3700, 25, 19, 0, 1, 4000, 1000, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 19, 3, 1, 4000, 3000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_HIGH_SS_2
    {-1, 0, 7, 25, 0, 0, 1, 2600, 25, 19, 0, 1, 2900, 1000, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 19, 3, 1, 2900, 3000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_MED_SS_2
    {-1, 0, 7, 25, 0, 0, 1, 1300, 25, 19, 0, 1, 1450, 1000, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 19, 3, 1, 1450, 3000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_LOW_SS_2
    {-1, 0, 10, 25, 0, 0, 1, 3700, 25, 9, 0, 1, 4000, 500, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 19, 3, 1, 4000, 500, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 9, 6, 1, 4000, 3000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_HIGH_SLS
    {-1, 0, 10, 25, 0, 0, 1, 2600, 25, 9, 0, 1, 2900, 500, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 19, 3, 1, 2900, 500, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 9, 6, 1, 2900, 3000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_MED_SLS
    {-1, 0, 10, 25, 0, 0, 1, 1300, 25, 9, 0, 1, 1450, 500, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 19, 3, 1, 1450, 500, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 9, 6, 1, 1450, 3000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_LOW_SLS
    {-1, 0, 13, 25, 0, 0, 1, 3700, 25, 9, 0, 1, 4000, 500, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 9, 3, 1, 4000, 500, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 9, 6, 1, 4000, 500, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 9, 9, 1, 4000, 2500, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_HIGH_S_X4
    {-1, 0, 13, 25, 0, 0, 1, 2600, 25, 9, 0, 1, 2900, 500, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 9, 3, 1, 2900, 500, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 9, 6, 1, 2900, 500, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 9, 9, 1, 2900, 2500, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_MED_S_X4
    {-1, 0, 13, 25, 0, 0, 1, 1300, 25, 9, 0, 1, 1450, 500, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 9, 3, 1, 1450, 500, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 9, 6, 1, 1450, 500, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 9, 9, 1, 1450, 2500, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_LOW_S_X4
    {-1, 0, 4, 25, 0, 0, 1, 3700, 25, 19, 0, 1, 4000, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_HIGH_PBX_L
    {-1, 0, 4, 25, 0, 0, 1, 2600, 25, 19, 0, 1, 2900, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_MED_PBX_L
    {-1, 0, 4, 25, 0, 0, 1, 1300, 25, 19, 0, 1, 1450, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_LOW_PBX_L
    {-1, 0, 7, 25, 0, 0, 1, 3700, 25, 7, 0, 1, 4000, 200, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 7, 3, 1, 4000, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_HIGH_PBX_SS
    {-1, 0, 7, 25, 0, 0, 1, 2600, 25, 7, 0, 1, 2900, 200, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 7, 3, 1, 2900, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_MED_PBX_SS
    {-1, 0, 7, 25, 0, 0, 1, 1300, 25, 7, 0, 1, 1450, 200, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 7, 3, 1, 1450, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_LOW_PBX_SS
    {-1, 0, 10, 25, 0, 0, 1, 3700, 25, 7, 0, 1, 4000, 200, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 7, 3, 1, 4000, 200, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 15, 6, 1, 4000, 1000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_HIGH_PBX_SSL
    {-1, 0, 10, 25, 0, 0, 1, 2600, 25, 7, 0, 1, 2900, 200, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 7, 3, 1, 2900, 200, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 15, 6, 1, 2900, 1000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_MED_PBX_SSL
    {-1, 0, 10, 25, 0, 0, 1, 1300, 25, 7, 0, 1, 1450, 200, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 7, 3, 1, 1450, 200, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 15, 6, 1, 1450, 1000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_LOW_PBX_SSL
    {-1, 0, 10, 25, 0, 0, 1, 3700, 25, 7, 0, 1, 4000, 200, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 15, 3, 1, 4000, 200, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 7, 6, 1, 4000, 1000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_HIGH_PBX_SLS
    {-1, 0, 10, 25, 0, 0, 1, 2600, 25, 7, 0, 1, 2900, 200, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 15, 3, 1, 2900, 200, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 7, 6, 1, 2900, 1000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_MED_PBX_SLS
    {-1, 0, 10, 25, 0, 0, 1, 1300, 25, 7, 0, 1, 1450, 200, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 15, 3, 1, 1450, 200, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 7, 6, 1, 1450, 1000, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_LOW_PBX_SLS
    {-1, 0, 13, 25, 0, 0, 1, 3700, 25, 7, 0, 1, 4000, 200, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 7, 3, 1, 4000, 200, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 7, 6, 1, 4000, 200, 0, 0, 0, 25, 0, 0, 1, 3700, 25, 7, 9, 1, 4000, 800, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_HIGH_PBX_S_X4
    {-1, 0, 13, 25, 0, 0, 1, 2600, 25, 7, 0, 1, 2900, 200, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 7, 3, 1, 2900, 200, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 7, 6, 1, 2900, 200, 0, 0, 0, 25, 0, 0, 1, 2600, 25, 7, 9, 1, 2900, 800, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_MED_PBX_S_X4
    {-1, 0, 13, 25, 0, 0, 1, 1300, 25, 7, 0, 1, 1450, 200, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 7, 3, 1, 1450, 200, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 7, 6, 1, 1450, 200, 0, 0, 0, 25, 0, 0, 1, 1300, 25, 7, 9, 1, 1450, 800, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_LOW_PBX_S_X4
    {0, 0, 6, 62, 0, 0, 1, 1109, 62, 0, 0, 1, 784, 62, 0, 0, 1, 740, 62, 0, 0, 1, 622, 62, 0, 0, 1, 1109, 0, 0, 0, 0}, // TONE_CDMA_ALERT_NETWORK_LITE
    {0, 0, 4, 62, 0, 0, 1, 1245, 62, 2, 0, 1, 659, 62, 0, 0, 1, 1245, 0, 0, 0, 0}, // TONE_CDMA_ALERT_AUTOREDIAL_LITE
    {0, 0, 2, 400, 0, 0, 2, 1150, 770, 0, 0, 0, 0}, // TONE_CDMA_ONE_MIN_BEEP
    {0, 0, 2, 120, 0, 0, 2, 941, 1477, 0, 0, 0, 0}, // TONE_CDMA_KEYPAD_VOLUME_KEY_LITE
    {0, 0, 3, 375, 0, 0, 1, 587, 125, 0, 0, 1, 1175, 0, 0, 0, 0}, // TONE_CDMA_PRESSHOLDKEY_LITE
    {0, 0, 9, 62, 0, 0, 1, 587, 62, 0, 0, 1, 784, 62, 0, 0, 1, 831, 62, 0, 0, 1, 784, 62, 0, 0, 1, 1109, 62, 0, 0, 1, 784, 62, 0, 0, 1, 831, 62, 0, 0, 1, 784, 0, 0, 0, 0}, // TONE_CDMA_ALERT_INCALL_LITE
    {-1, 0, 4, 125, 0, 0, 1, 941, 10, 2, 0, 0, 4990, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_EMERGENCY_RINGBACK
    {2, 0, 3, 125, 0, 0, 1, 1319, 125, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_ALERT_CALL_GUARD
    {0, 0, 3, 125, 0, 0, 1, 1047, 125, 0, 0, 1, 370, 0, 0, 0, 0}, // TONE_CDMA_SOFT_ERROR_LITE
    {0, 0, 4, 125, 0, 0, 1, 1480, 125, 0, 0, 1, 1397, 125, 0, 0, 1, 784, 0, 0, 0, 0}, // TONE_CDMA_CALLDROP_LITE
    {0, 0, 3, 500, 0, 0, 1, 425, 500, 0, 0, 0, 0, 0, 0, 0}, // TONE_CDMA_NETWORK_BUSY_ONE_SHOT
    {0, 0, 2, 400, 0, 0, 2, 1150, 770, 0, 0, 0, 0}, // TONE_CDMA_ABBR_ALERT
    {0, 0, 1, 0, 0, 0, 0}, // TONE_CDMA_SIGNAL_OFF
    {-1, 0, 2, -1, 0, 0, 2, 350, 440, 0, 0, 0, 0}, // TONE_ANSI_DIAL
    {-1, 0, 3, 500, 0, 0, 2, 480, 620, 500, 0, 0, 0, 0, 0, 0, 0}, // TONE_ANSI_BUSY
    {-1, 0, 3, 250, 0, 0, 2, 480, 620, 250, 0, 0, 0, 0, 0, 0, 0}, // TONE_ANSI_CONGESTION
    {-1, 1, 6, 300, 0, 0, 1, 440, 9700, 0, 0, 0, 100, 0, 0, 1, 440, 100, 0, 0, 0, 100, 0, 0, 1, 440, 0, 0, 0, 0}, // TONE_ANSI_CALL_WAITING
    {-1, 0, 3, 2000, 0, 0, 2, 440, 480, 4000, 0, 0, 0, 0, 0, 0, 0}, // TONE_ANSI_RINGTONE
    {-1, 0, 2, -1, 0, 0, 1, 400, 0, 0, 0, 0}, // TONE_JAPAN_DIAL
    {-1, 0, 3, 500, 0, 0, 1, 400, 500, 0, 0, 0, 0, 0, 0, 0}, // TONE_JAPAN_BUSY
    {-1, 0, 3, 1000, 0, 0, 1, 400, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_JAPAN_RADIO_ACK
    {-1, 0, 3, 1000, 0, 0, 1, 400, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_JAPAN_RINGTONE
    {-1, 0, 3, 375, 0, 0, 1, 400, 375, 0, 0, 0, 0, 0, 0, 0}, // TONE_GB_BUSY
    {-1, 0, 5, 400, 0, 0, 1, 400, 350, 0, 0, 0, 225, 0, 0, 1, 400, 525, 0, 0, 0, 0, 0, 0, 0}, // TONE_GB_CONGESTION
    {-1, 0, 5, 400, 0, 0, 2, 400, 450, 200, 0, 0, 0, 400, 0, 0, 2, 400, 450, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_GB_RINGTONE
    {-1, 0, 2, -1, 0, 0, 3, 400, 425, 450, 0, 0, 0, 0}, // TONE_AUSTRALIA_DIAL
    {-1, 0, 5, 400, 0, 0, 2, 400, 450, 200, 0, 0, 0, 400, 0, 0, 2, 400, 450, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_AUSTRALIA_RINGTONE
    {-1, 0, 3, 375, 0, 0, 1, 425, 375, 0, 0, 0, 0, 0, 0, 0}, // TONE_AUSTRALIA_BUSY
    {-1, 0, 5, 200, 0, 0, 1, 425, 200, 0, 0, 0, 200, 0, 0, 1, 425, 4400, 0, 0, 0, 0, 0, 0, 0}, // TONE_AUSTRALIA_CALL_WAITING
    {-1, 0, 3, 375, 0, 0, 1, 425, 375, 0, 0, 0, 0, 0, 0, 0}, // TONE_AUSTRALIA_CONGESTION
    {-1, 0, 3, 750, 0, 0, 1, 425, 750, 0, 0, 0, 0, 0, 0, 0}, // TONE_SG_BUSY
    {-1, 0, 5, 400, 0, 0, 3, 401, 425, 449, 200, 0, 0, 0, 400, 0, 0, 3, 401, 425, 449, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_SG_RINGTONE
    {-1, 0, 3, 500, 0, 0, 2, 480, 620, 500, 0, 0, 0, 0, 0, 0, 0}, // TONE_HK_BUSY
    {-1, 0, 5, 400, 0, 0, 2, 440, 480, 200, 0, 0, 0, 400, 0, 0, 2, 440, 480, 3000, 0, 0, 0, 0, 0, 0, 0}, // TONE_HK_RINGTONE
    {-1, 0, 5, 400, 0, 0, 2, 400, 450, 200, 0, 0, 0, 400, 0, 0, 2, 400, 450, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_IE_RINGTONE
    {-1, 0, 5, 180, 0, 0, 1, 425, 200, 0, 0, 0, 200, 0, 0, 1, 425, 4500, 0, 0, 0, 0, 0, 0, 0}, // TONE_IE_CALL_WAITING
    {-1, 0, 2, -1, 0, 0, 3, 375, 400, 425, 0, 0, 0, 0}, // TONE_INDIA_DIAL
    {-1, 0, 3, 750, 0, 0, 1, 400, 750, 0, 0, 0, 0, 0, 0, 0}, // TONE_INDIA_BUSY
    {-1, 0, 3, 250, 0, 0, 1, 400, 250, 0, 0, 0, 0, 0, 0, 0}, // TONE_INDIA_CONGESTION
    {-1, 0, 5, 200, 0, 0, 1, 400, 100, 0, 0, 0, 200, 0, 0, 1, 400, 7500, 0, 0, 0, 0, 0, 0, 0}, // TONE_INDIA_CALL_WAITING
    {-1, 0, 5, 400, 0, 0, 3, 375, 400, 425, 200, 0, 0, 0, 400, 0, 0, 3, 375, 400, 425, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_INDIA_RINGTONE
    {-1, 0, 3, 1000, 0, 0, 2, 440, 480, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_TW_RINGTONE
    {3, 0, 3, 200, 0, 0, 1, 400, 3000, 0, 0, 0, 0, 0, 0, 0}, // TONE_NZ_CALL_WAITING
    {-1, 0, 3, 500, 0, 0, 1, 425, 250, 0, 0, 0, 0, 0, 0, 0}, // TONE_MY_CONGESTION
    {-1, 0, 5, 400, 0, 0, 1, 425, 200, 0, 0, 0, 400, 0, 0, 1, 425, 2000, 0, 0, 0, 0, 0, 0, 0}, // TONE_MY_RINGTONE
  };
  /** the supervisory tones of each region but CEPT (sToneMappingTable) */
  static final int[][] REGION_TONES = {
    {99, 100, 101, 19, 20, 21, 102, 103}, // ANSI
    {104, 105, 18, 106, 20, 21, 22, 107}, // JAPAN
    {99, 108, 109, 19, 20, 21, 22, 110}, // GB
    {111, 113, 115, 19, 20, 21, 114, 112}, // AUSTRALIA
    {16, 116, 18, 19, 20, 21, 22, 117}, // SINGAPORE
    {16, 118, 18, 19, 20, 21, 22, 119}, // HONGKONG
    {16, 17, 18, 19, 20, 21, 121, 120}, // IRELAND
    {122, 123, 124, 19, 20, 21, 125, 126}, // INDIA
    {16, 17, 18, 19, 20, 21, 22, 127}, // TAIWAN
    {104, 105, 18, 19, 20, 21, 128, 110}, // NEW
    {16, 17, 129, 19, 20, 21, 22, 130}, // MALAYSIA
  };
}
