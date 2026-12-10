Test media made for these tests with FFmpeg from its synthetic sources (lavfi testsrc and sine): a 1 s 64x48 test
pattern with a 440 Hz tone (clip.mp4: H.264 and AAC; clip.webm: VP8 and Vorbis) and 440 Hz tones (tone.*).
tone-cenc.mp4 is half a second of the tone in AAC (16 kHz mono) encrypted with FFmpeg's cenc-aes-ctr, key id
a0a1a2a3a4a5a6a7a8a9aaabacadaeaf and key 00112233445566778899aabbccddeeff (a test key, for the ClearKey check).
