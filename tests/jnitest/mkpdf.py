#!/usr/bin/env python3
"""Writes the test's PDFs (assets/forms.pdf, and assets/secret.pdf: the same, RC4-encrypted with the user password
"secret"): two pages (the second rotated), Helvetica and Times text, a red rectangle, a 2x2 image with alt text, a
URI link and a go-to link, and an AcroForm with a text field, a check box and a combo box.

  python3 tests/jnitest/mkpdf.py tests/jnitest/assets/forms.pdf tests/jnitest/assets/secret.pdf
"""
import sys, zlib, hashlib

def rc4(key, data):
    s = list(range(256)); j = 0; out = bytearray()
    for i in range(256):
        j = (j + s[i] + key[i % len(key)]) & 0xff; s[i], s[j] = s[j], s[i]
    i = j = 0
    for b in data:
        i = (i + 1) & 0xff; j = (j + s[i]) & 0xff; s[i], s[j] = s[j], s[i]
        out.append(b ^ s[(s[i] + s[j]) & 0xff])
    return bytes(out)

PAD = bytes([0x28,0xBF,0x4E,0x5E,0x4E,0x75,0x8A,0x41,0x64,0x00,0x4E,0x56,0xFF,0xFA,0x01,0x08,0x2E,0x2E,0x00,0xB6,0xD0,0x68,0x3E,0x80,0x2F,0x0C,0xA9,0xFE,0x64,0x53,0x69,0x7A])

def build(out, password=None):
    objs = {}
    def esc(s): return s.replace('\\','\\\\').replace('(','\\(').replace(')','\\)')
    content1 = ("BT /F1 24 Tf 72 700 Td (Hello PDF World) Tj ET\n"
                "BT /F1 12 Tf 72 660 Td (Visit https://example.com today) Tj 0 -16 Td (Second line here) Tj ET\n"
                "1 0 0 rg 72 560 100 50 re f\n"
                "/Figure <</Alt (A tiny picture)>> BDC q 40 0 0 40 300 560 cm /Im1 Do Q EMC\n"
                "BT /F2 14 Tf 72 500 Td (Times text) Tj ET\n")
    content2 = "BT /F1 18 Tf 72 500 Td (Second page) Tj ET\n"
    img = bytes([255,0,0, 0,255,0, 0,0,255, 255,255,255])
    ap_yes = "0 0 1 rg 2 2 10 10 re f"
    ap_off = ""
    objs[1] = "<< /Type /Catalog /Pages 2 0 R /AcroForm << /Fields [10 0 R 11 0 R 12 0 R] /DA (/Helv 0 Tf 0 g) >> >>"
    objs[2] = "<< /Type /Pages /Kids [3 0 R 4 0 R] /Count 2 /MediaBox [0 0 612 792] >>"
    objs[3] = ("<< /Type /Page /Parent 2 0 R /Contents 5 0 R /Resources << /Font << /F1 7 0 R /F2 8 0 R >> /XObject << /Im1 9 0 R >> >> "
               "/Annots [13 0 R 14 0 R 10 0 R 11 0 R 12 0 R] >>")
    objs[4] = "<< /Type /Page /Parent 2 0 R /Rotate 90 /Contents 6 0 R /Resources << /Font << /F1 7 0 R >> >> >>"
    objs[5] = ("stream", "<< >>", content1.encode())
    objs[6] = ("stream", "<< >>", content2.encode())
    objs[7] = "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"
    objs[8] = "<< /Type /Font /Subtype /Type1 /BaseFont /Times-Roman >>"
    objs[9] = ("stream", "<< /Type /XObject /Subtype /Image /Width 2 /Height 2 /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode >>", zlib.compress(img))
    objs[10] = "<< /Type /Annot /Subtype /Widget /FT /Tx /T (name) /TU (Your name) /V (Ann) /DA (/Helv 12 Tf 0 g) /Rect [72 400 272 420] /P 3 0 R /MaxLen 20 >>"
    objs[11] = "<< /Type /Annot /Subtype /Widget /FT /Btn /T (agree) /V /Off /AS /Off /Rect [72 370 86 384] /P 3 0 R /AP << /N << /Yes 15 0 R /Off 16 0 R >> >> >>"
    objs[12] = "<< /Type /Annot /Subtype /Widget /FT /Ch /Ff 131072 /T (color) /Opt [(Red) (Green) (Blue)] /V (Green) /DA (/Helv 10 Tf 0 g) /Rect [72 330 172 350] /P 3 0 R >>"
    objs[13] = "<< /Type /Annot /Subtype /Link /Rect [72 540 172 555] /A << /S /URI /URI (http://example.org/) >> >>"
    objs[14] = "<< /Type /Annot /Subtype /Link /Rect [72 520 172 535] /Dest [4 0 R /XYZ 0 792 0] >>"
    objs[15] = ("stream", "<< /Type /XObject /Subtype /Form /BBox [0 0 14 14] >>", ap_yes.encode())
    objs[16] = ("stream", "<< /Type /XObject /Subtype /Form /BBox [0 0 14 14] >>", ap_off.encode())
    fid = hashlib.md5(b'apk2web test').digest()
    key = None
    if password is not None:
        # RC4 40-bit, revision 2, owner password = user password
        P = -44
        okey = hashlib.md5((password.encode() + PAD)[:32]).digest()[:5]
        O = rc4(okey, (password.encode() + PAD)[:32])
        m = hashlib.md5()
        m.update((password.encode() + PAD)[:32]); m.update(O); m.update((P & 0xffffffff).to_bytes(4, 'little')); m.update(fid)
        key = m.digest()[:5]
        U = rc4(key, PAD)
        objs[17] = "<< /Filter /Standard /V 1 /R 2 /Length 40 /P %d /O <%s> /U <%s> >>" % (P, O.hex(), U.hex())
    def okey_for(n):
        return hashlib.md5(key + n.to_bytes(3, 'little') + (0).to_bytes(2, 'little')).digest()[:10]
    import re
    def enc_strings(n, s):
        if key is None or n == 17: return s
        def rep(mt):
            raw = mt.group(1).replace('\\(', '(').replace('\\)', ')').replace('\\\\', '\\').encode('latin-1')
            return '<' + rc4(okey_for(n), raw).hex() + '>'
        return re.sub(r'\(((?:[^()\\]|\\.)*)\)', rep, s)
    data = bytearray(b"%PDF-1.4\n%\xe2\xe3\xcf\xd3\n")
    offs = {}
    for n in sorted(objs):
        offs[n] = len(data)
        o = objs[n]
        if isinstance(o, tuple):
            _, d, raw = o
            if key is not None: raw = rc4(okey_for(n), raw)
            d = enc_strings(n, d)
            d = d[:-2] + " /Length %d >>" % len(raw)
            data += b"%d 0 obj\n%s\nstream\n" % (n, d.encode('latin-1')) + raw + b"\nendstream\nendobj\n"
        else:
            data += b"%d 0 obj\n%s\nendobj\n" % (n, enc_strings(n, o).encode('latin-1'))
    xref = len(data)
    mx = max(objs)
    data += b"xref\n0 %d\n0000000000 65535 f \n" % (mx + 1)
    for n in range(1, mx + 1):
        data += b"%010d 00000 n \n" % offs[n] if n in offs else b"0000000000 65535 f \n"
    tr = "<< /Size %d /Root 1 0 R /ID [<%s> <%s>]" % (mx + 1, fid.hex(), fid.hex())
    if key is not None: tr += " /Encrypt 17 0 R"
    data += b"trailer\n" + (tr + " >>").encode() + b"\nstartxref\n%d\n%%%%EOF\n" % xref
    open(out, 'wb').write(bytes(data))

build(sys.argv[1])
build(sys.argv[2], 'secret')
