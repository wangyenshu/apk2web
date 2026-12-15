# android.renderscript

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## Allocation — framework; API 11+, deprecated in 31 (91 +, 0 *, 0 ~, 0 -)

```
+ copy1DRangeFrom(int, int, Allocation, int): void  [API 14+, deprecated in 31]
+ copy1DRangeFrom(int, int, Object): void  [API 21+, deprecated in 31]
+ copy1DRangeFrom(int, int, byte[]): void  [API 11+, deprecated in 31]
+ copy1DRangeFrom(int, int, float[]): void  [API 11+, deprecated in 31]
+ copy1DRangeFrom(int, int, int[]): void  [API 11+, deprecated in 31]
+ copy1DRangeFrom(int, int, short[]): void  [API 11+, deprecated in 31]
+ copy1DRangeFromUnchecked(int, int, Object): void  [API 21+, deprecated in 31]
+ copy1DRangeFromUnchecked(int, int, byte[]): void  [API 11+, deprecated in 31]
+ copy1DRangeFromUnchecked(int, int, float[]): void  [API 11+, deprecated in 31]
+ copy1DRangeFromUnchecked(int, int, int[]): void  [API 11+, deprecated in 31]
+ copy1DRangeFromUnchecked(int, int, short[]): void  [API 11+, deprecated in 31]
+ copy1DRangeTo(int, int, Object): void  [API 23+, deprecated in 31]
+ copy1DRangeTo(int, int, byte[]): void  [API 23+, deprecated in 31]
+ copy1DRangeTo(int, int, float[]): void  [API 23+, deprecated in 31]
+ copy1DRangeTo(int, int, int[]): void  [API 23+, deprecated in 31]
+ copy1DRangeTo(int, int, short[]): void  [API 23+, deprecated in 31]
+ copy1DRangeToUnchecked(int, int, Object): void  [API 23+, deprecated in 31]
+ copy1DRangeToUnchecked(int, int, byte[]): void  [API 23+, deprecated in 31]
+ copy1DRangeToUnchecked(int, int, float[]): void  [API 23+, deprecated in 31]
+ copy1DRangeToUnchecked(int, int, int[]): void  [API 23+, deprecated in 31]
+ copy1DRangeToUnchecked(int, int, short[]): void  [API 23+, deprecated in 31]
+ copy2DRangeFrom(int, int, Bitmap): void  [API 11+, deprecated in 31]
+ copy2DRangeFrom(int, int, int, int, Allocation, int, int): void  [API 14+, deprecated in 31]
+ copy2DRangeFrom(int, int, int, int, Object): void  [API 21+, deprecated in 31]
+ copy2DRangeFrom(int, int, int, int, byte[]): void  [API 11+, deprecated in 31]
+ copy2DRangeFrom(int, int, int, int, float[]): void  [API 11+, deprecated in 31]
+ copy2DRangeFrom(int, int, int, int, int[]): void  [API 11+, deprecated in 31]
+ copy2DRangeFrom(int, int, int, int, short[]): void  [API 11+, deprecated in 31]
+ copy2DRangeTo(int, int, int, int, Object): void  [API 23+, deprecated in 31]
+ copy2DRangeTo(int, int, int, int, byte[]): void  [API 23+, deprecated in 31]
+ copy2DRangeTo(int, int, int, int, float[]): void  [API 23+, deprecated in 31]
+ copy2DRangeTo(int, int, int, int, int[]): void  [API 23+, deprecated in 31]
+ copy2DRangeTo(int, int, int, int, short[]): void  [API 23+, deprecated in 31]
+ copy3DRangeFrom(int, int, int, int, int, int, Allocation, int, int, int): void  [API 23+, deprecated in 31]
+ copy3DRangeFrom(int, int, int, int, int, int, Object): void  [API 23+, deprecated in 31]
+ copy3DRangeTo(int, int, int, int, int, int, Object): void  [API 23+, deprecated in 31]
+ copyFrom(Allocation): void  [API 18+, deprecated in 31]
+ copyFrom(BaseObj[]): void  [API 11+, deprecated in 31]
+ copyFrom(Bitmap): void  [API 11+, deprecated in 31]
+ copyFrom(Object): void  [API 21+, deprecated in 31]
+ copyFrom(byte[]): void  [API 11+, deprecated in 31]
+ copyFrom(float[]): void  [API 11+, deprecated in 31]
+ copyFrom(int[]): void  [API 11+, deprecated in 31]
+ copyFrom(short[]): void  [API 11+, deprecated in 31]
+ copyFromUnchecked(Object): void  [API 21+, deprecated in 31]
+ copyFromUnchecked(byte[]): void  [API 11+, deprecated in 31]
+ copyFromUnchecked(float[]): void  [API 11+, deprecated in 31]
+ copyFromUnchecked(int[]): void  [API 11+, deprecated in 31]
+ copyFromUnchecked(short[]): void  [API 11+, deprecated in 31]
+ copyTo(Bitmap): void  [API 11+, deprecated in 31]
+ copyTo(Object): void  [API 21+, deprecated in 31]
+ copyTo(byte[]): void  [API 11+, deprecated in 31]
+ copyTo(float[]): void  [API 11+, deprecated in 31]
+ copyTo(int[]): void  [API 11+, deprecated in 31]
+ copyTo(short[]): void  [API 11+, deprecated in 31]
+ createAllocations(RenderScript, Type, int, int): Allocation[] [static]  [API 24+, deprecated in 31]
+ createCubemapFromBitmap(RenderScript, Bitmap): Allocation [static]  [API 11+, deprecated in 31]
+ createCubemapFromBitmap(RenderScript, Bitmap, Allocation.MipmapControl, int): Allocation [static]  [API 11+, deprecated in 31]
+ createCubemapFromCubeFaces(RenderScript, Bitmap, Bitmap, Bitmap, Bitmap, Bitmap, Bitmap): Allocation [static]  [API 11+, deprecated in 31]
+ createCubemapFromCubeFaces(RenderScript, Bitmap, Bitmap, Bitmap, Bitmap, Bitmap, Bitmap, Allocation.MipmapControl, int): Allocation [static]  [API 11+, deprecated in 31]
+ createFromBitmap(RenderScript, Bitmap): Allocation [static]  [API 11+, deprecated in 31]
+ createFromBitmap(RenderScript, Bitmap, Allocation.MipmapControl, int): Allocation [static]  [API 11+, deprecated in 31]
+ createFromBitmapResource(RenderScript, Resources, int): Allocation [static]  [API 11+, deprecated in 31]
+ createFromBitmapResource(RenderScript, Resources, int, Allocation.MipmapControl, int): Allocation [static]  [API 11+, deprecated in 31]
+ createFromString(RenderScript, String, int): Allocation [static]  [API 11+, deprecated in 31]
+ createSized(RenderScript, Element, int): Allocation [static]  [API 11+, deprecated in 31]
+ createSized(RenderScript, Element, int, int): Allocation [static]  [API 11+, deprecated in 31]
+ createTyped(RenderScript, Type): Allocation [static]  [API 11+, deprecated in 31]
+ createTyped(RenderScript, Type, Allocation.MipmapControl, int): Allocation [static]  [API 11+, deprecated in 31]
+ createTyped(RenderScript, Type, int): Allocation [static]  [API 11+, deprecated in 31]
+ destroy(): void  [API 11+]
+ finalize(): void  [API 11+]
+ generateMipmaps(): void  [API 11+, deprecated in 31]
+ getByteBuffer(): ByteBuffer  [API 24+, deprecated in 31]
+ getBytesSize(): int  [API 16+, deprecated in 31]
+ getElement(): Element  [API 16+, deprecated in 31]
+ getStride(): long  [API 24+, deprecated in 31]
+ getSurface(): Surface  [API 16+, deprecated in 31]
+ getTimeStamp(): long  [API 24+, deprecated in 31]
+ getType(): Type  [API 11+, deprecated in 31]
+ getUsage(): int  [API 16+, deprecated in 31]
+ ioReceive(): void  [API 16+, deprecated in 31]
+ ioSend(): void  [API 16+, deprecated in 31]
+ resize(int): void  [API 11+, deprecated in 18]
+ setAutoPadding(boolean): void  [API 23+, deprecated in 31]
+ setFromFieldPacker(int, FieldPacker): void  [API 11+, deprecated in 31]
+ setFromFieldPacker(int, int, FieldPacker): void  [API 11+, deprecated in 31]
+ setFromFieldPacker(int, int, int, int, FieldPacker): void  [API 23+, deprecated in 31]
+ setOnBufferAvailableListener(Allocation.OnBufferAvailableListener): void  [API 19+, deprecated in 31]
+ setSurface(Surface): void  [API 16+, deprecated in 31]
+ syncAll(int): void  [API 11+, deprecated in 31]
```

## Allocation.MipmapControl — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ MIPMAP_FULL [field]  [API 11+, deprecated in 31]
+ MIPMAP_NONE [field]  [API 11+, deprecated in 31]
+ MIPMAP_ON_SYNC_TO_TEXTURE [field]  [API 11+, deprecated in 31]
+ valueOf(String): Allocation.MipmapControl [static]  [API 11+]
+ values(): Allocation.MipmapControl[] [static]  [API 11+]
```

## Allocation.OnBufferAvailableListener — framework; API 19+, deprecated in 31 (1 +, 0 *, 0 ~, 0 -)

```
+ onBufferAvailable(Allocation): void  [API 19+, deprecated in 31]
```

## AllocationAdapter — framework; API 11+, deprecated in 31 (18 +, 0 *, 1 ~, 0 -)

```
+ create1D(RenderScript, Allocation): AllocationAdapter [static]  [API 14+, deprecated in 31]
+ create2D(RenderScript, Allocation): AllocationAdapter [static]  [API 11+, deprecated in 31]
+ createTyped(RenderScript, Allocation, Type): AllocationAdapter [static]  [API 23+, deprecated in 31]
+ readData(float[]): void  [API 11-13, removed in 14]
+ readData(int[]): void  [API 11-13, removed in 14]
~ resize(int): void  [API 11+]
+ setFace(Type.CubemapFace): void  [API 11+, deprecated in 31]
+ setLOD(int): void  [API 11+, deprecated in 31]
+ setX(int): void  [API 23+, deprecated in 31]
+ setY(int): void  [API 11+, deprecated in 31]
+ setZ(int): void  [API 11+, deprecated in 31]
+ subData(int, FieldPacker): void  [API 11-13, removed in 14]
+ subData1D(int, int, byte[]): void  [API 11-13, removed in 14]
+ subData1D(int, int, float[]): void  [API 11-13, removed in 14]
+ subData1D(int, int, int[]): void  [API 11-13, removed in 14]
+ subData1D(int, int, short[]): void  [API 11-13, removed in 14]
+ subData2D(int, int, int, int, float[]): void  [API 11-13, removed in 14]
+ subData2D(int, int, int, int, int[]): void  [API 11-13, removed in 14]
+ subElementData(int, int, FieldPacker): void  [API 11-13, removed in 14]
```

## BaseObj — framework; API 11+, deprecated in 31 (6 +, 0 *, 0 ~, 0 -)

```
+ destroy(): void  [API 11+, deprecated in 31]
+ equals(Object): boolean  [API 11+]
+ finalize(): void  [API 11+]
+ getName(): String  [API 14+, deprecated in 31]
+ hashCode(): int  [API 11+]
+ setName(String): void  [API 11+, deprecated in 31]
```

## Byte2 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Byte2()  [API 11+, deprecated in 31]
+ Byte2(byte, byte)  [API 14+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
```

## Byte3 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Byte3()  [API 11+, deprecated in 31]
+ Byte3(byte, byte, byte)  [API 14+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
+ z [field]  [API 11+, deprecated in 31]
```

## Byte4 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Byte4()  [API 11+, deprecated in 31]
+ Byte4(byte, byte, byte, byte)  [API 14+, deprecated in 31]
+ w [field]  [API 11+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
+ z [field]  [API 11+, deprecated in 31]
```

## Double2 — framework; API 14+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Double2()  [API 14+, deprecated in 31]
+ Double2(double, double)  [API 14+, deprecated in 31]
+ x [field]  [API 14+, deprecated in 31]
+ y [field]  [API 14+, deprecated in 31]
```

## Double3 — framework; API 14+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Double3()  [API 14+, deprecated in 31]
+ Double3(double, double, double)  [API 14+, deprecated in 31]
+ x [field]  [API 14+, deprecated in 31]
+ y [field]  [API 14+, deprecated in 31]
+ z [field]  [API 14+, deprecated in 31]
```

## Double4 — framework; API 14+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Double4()  [API 14+, deprecated in 31]
+ Double4(double, double, double, double)  [API 14+, deprecated in 31]
+ w [field]  [API 14+, deprecated in 31]
+ x [field]  [API 14+, deprecated in 31]
+ y [field]  [API 14+, deprecated in 31]
+ z [field]  [API 14+, deprecated in 31]
```

## Element — framework; API 11+, deprecated in 31 (80 +, 0 *, 0 ~, 0 -)

```
+ ALLOCATION(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ A_8(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ BOOLEAN(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ ELEMENT(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ F16(RenderScript): Element [static]  [API 23+, deprecated in 31]
+ F16_2(RenderScript): Element [static]  [API 23+, deprecated in 31]
+ F16_3(RenderScript): Element [static]  [API 23+, deprecated in 31]
+ F16_4(RenderScript): Element [static]  [API 23+, deprecated in 31]
+ F32(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ F32_2(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ F32_3(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ F32_4(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ F64(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ F64_2(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ F64_3(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ F64_4(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ FONT(RenderScript): Element [static]  [API 16+, deprecated in 31]
+ I16(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ I16_2(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ I16_3(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ I16_4(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ I32(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ I32_2(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ I32_3(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ I32_4(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ I64(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ I64_2(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ I64_3(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ I64_4(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ I8(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ I8_2(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ I8_3(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ I8_4(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ MATRIX4X4(RenderScript): Element [static]  [API 11+, deprecated in 16]
+ MATRIX_2X2(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ MATRIX_3X3(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ MATRIX_4X4(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ MESH(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ PROGRAM_FRAGMENT(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ PROGRAM_RASTER(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ PROGRAM_STORE(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ PROGRAM_VERTEX(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ RGBA_4444(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ RGBA_5551(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ RGBA_8888(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ RGB_565(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ RGB_888(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ SAMPLER(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ SCRIPT(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ TYPE(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ U16(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ U16_2(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ U16_3(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ U16_4(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ U32(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ U32_2(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ U32_3(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ U32_4(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ U64(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ U64_2(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ U64_3(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ U64_4(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ U8(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ U8_2(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ U8_3(RenderScript): Element [static]  [API 14+, deprecated in 31]
+ U8_4(RenderScript): Element [static]  [API 11+, deprecated in 31]
+ YUV(RenderScript): Element [static]  [API 19+, deprecated in 31]
+ createPixel(RenderScript, Element.DataType, Element.DataKind): Element [static]  [API 11+, deprecated in 31]
+ createVector(RenderScript, Element.DataType, int): Element [static]  [API 11+, deprecated in 31]
+ getBytesSize(): int  [API 16+, deprecated in 31]
+ getDataKind(): Element.DataKind  [API 16+, deprecated in 31]
+ getDataType(): Element.DataType  [API 16+, deprecated in 31]
+ getSubElement(int): Element  [API 16+, deprecated in 31]
+ getSubElementArraySize(int): int  [API 16+, deprecated in 31]
+ getSubElementCount(): int  [API 16+, deprecated in 31]
+ getSubElementName(int): String  [API 16+, deprecated in 31]
+ getSubElementOffsetBytes(int): int  [API 16+, deprecated in 31]
+ getVectorSize(): int  [API 16+, deprecated in 31]
+ isCompatible(Element): boolean  [API 14+, deprecated in 31]
+ isComplex(): boolean  [API 11+, deprecated in 31]
```

## Element.Builder — framework; API 11+, deprecated in 31 (4 +, 0 *, 0 ~, 0 -)

```
+ Builder(RenderScript)  [API 11+, deprecated in 31]
+ add(Element, String): Element.Builder  [API 11+, deprecated in 31]
+ add(Element, String, int): Element.Builder  [API 11+, deprecated in 31]
+ create(): Element  [API 11+, deprecated in 31]
```

## Element.DataKind — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ PIXEL_A [field]  [API 11+, deprecated in 31]
+ PIXEL_DEPTH [field]  [API 14+, deprecated in 31]
+ PIXEL_L [field]  [API 11+, deprecated in 31]
+ PIXEL_LA [field]  [API 11+, deprecated in 31]
+ PIXEL_RGB [field]  [API 11+, deprecated in 31]
+ PIXEL_RGBA [field]  [API 11+, deprecated in 31]
+ PIXEL_YUV [field]  [API 18+, deprecated in 31]
+ USER [field]  [API 11+, deprecated in 31]
+ valueOf(String): Element.DataKind [static]  [API 11+]
+ values(): Element.DataKind[] [static]  [API 11+]
```

## Element.DataType — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ BOOLEAN [field]  [API 11+, deprecated in 31]
+ FLOAT_16 [field]  [API 23+, deprecated in 31]
+ FLOAT_32 [field]  [API 11+, deprecated in 31]
+ FLOAT_64 [field]  [API 11+, deprecated in 31]
+ MATRIX_2X2 [field]  [API 11+, deprecated in 31]
+ MATRIX_3X3 [field]  [API 11+, deprecated in 31]
+ MATRIX_4X4 [field]  [API 11+, deprecated in 31]
+ NONE [field]  [API 16+, deprecated in 31]
+ RS_ALLOCATION [field]  [API 11+, deprecated in 31]
+ RS_ELEMENT [field]  [API 11+, deprecated in 31]
+ RS_FONT [field]  [API 16+, deprecated in 31]
+ RS_MESH [field]  [API 11+, deprecated in 31]
+ RS_PROGRAM_FRAGMENT [field]  [API 11+, deprecated in 31]
+ RS_PROGRAM_RASTER [field]  [API 11+, deprecated in 31]
+ RS_PROGRAM_STORE [field]  [API 11+, deprecated in 31]
+ RS_PROGRAM_VERTEX [field]  [API 11+, deprecated in 31]
+ RS_SAMPLER [field]  [API 11+, deprecated in 31]
+ RS_SCRIPT [field]  [API 11+, deprecated in 31]
+ RS_TYPE [field]  [API 11+, deprecated in 31]
+ SIGNED_16 [field]  [API 11+, deprecated in 31]
+ SIGNED_32 [field]  [API 11+, deprecated in 31]
+ SIGNED_64 [field]  [API 11+, deprecated in 31]
+ SIGNED_8 [field]  [API 11+, deprecated in 31]
+ UNSIGNED_16 [field]  [API 11+, deprecated in 31]
+ UNSIGNED_32 [field]  [API 11+, deprecated in 31]
+ UNSIGNED_4_4_4_4 [field]  [API 11+, deprecated in 31]
+ UNSIGNED_5_5_5_1 [field]  [API 11+, deprecated in 31]
+ UNSIGNED_5_6_5 [field]  [API 11+, deprecated in 31]
+ UNSIGNED_64 [field]  [API 11+, deprecated in 31]
+ UNSIGNED_8 [field]  [API 11+, deprecated in 31]
+ valueOf(String): Element.DataType [static]  [API 11+]
+ values(): Element.DataType[] [static]  [API 11+]
```

## FieldPacker — framework; API 11+, deprecated in 31 (81 +, 0 *, 0 ~, 0 -)

```
+ FieldPacker(byte[])  [API 18+, deprecated in 31]
+ FieldPacker(int)  [API 11+, deprecated in 31]
+ addBoolean(boolean): void  [API 11+, deprecated in 31]
+ addF32(Float2): void  [API 11+, deprecated in 31]
+ addF32(Float3): void  [API 11+, deprecated in 31]
+ addF32(Float4): void  [API 11+, deprecated in 31]
+ addF32(float): void  [API 11+, deprecated in 31]
+ addF64(Double2): void  [API 14+, deprecated in 31]
+ addF64(Double3): void  [API 14+, deprecated in 31]
+ addF64(Double4): void  [API 14+, deprecated in 31]
+ addF64(double): void  [API 11+, deprecated in 31]
+ addI16(Short2): void  [API 11+, deprecated in 31]
+ addI16(Short3): void  [API 11+, deprecated in 31]
+ addI16(Short4): void  [API 11+, deprecated in 31]
+ addI16(short): void  [API 11+, deprecated in 31]
+ addI32(Int2): void  [API 11+, deprecated in 31]
+ addI32(Int3): void  [API 11+, deprecated in 31]
+ addI32(Int4): void  [API 11+, deprecated in 31]
+ addI32(int): void  [API 11+, deprecated in 31]
+ addI64(Long2): void  [API 14+, deprecated in 31]
+ addI64(Long3): void  [API 14+, deprecated in 31]
+ addI64(Long4): void  [API 14+, deprecated in 31]
+ addI64(long): void  [API 11+, deprecated in 31]
+ addI8(Byte2): void  [API 11+, deprecated in 31]
+ addI8(Byte3): void  [API 11+, deprecated in 31]
+ addI8(Byte4): void  [API 11+, deprecated in 31]
+ addI8(byte): void  [API 11+, deprecated in 31]
+ addMatrix(Matrix2f): void  [API 11+, deprecated in 31]
+ addMatrix(Matrix3f): void  [API 11+, deprecated in 31]
+ addMatrix(Matrix4f): void  [API 11+, deprecated in 31]
+ addObj(BaseObj): void  [API 11+, deprecated in 31]
+ addU16(Int2): void  [API 11+, deprecated in 31]
+ addU16(Int3): void  [API 11+, deprecated in 31]
+ addU16(Int4): void  [API 11+, deprecated in 31]
+ addU16(int): void  [API 11+, deprecated in 31]
+ addU32(Long2): void  [API 11+, deprecated in 31]
+ addU32(Long3): void  [API 11+, deprecated in 31]
+ addU32(Long4): void  [API 11+, deprecated in 31]
+ addU32(long): void  [API 11+, deprecated in 31]
+ addU64(Long2): void  [API 14+, deprecated in 31]
+ addU64(Long3): void  [API 14+, deprecated in 31]
+ addU64(Long4): void  [API 14+, deprecated in 31]
+ addU64(long): void  [API 11+, deprecated in 31]
+ addU8(Short2): void  [API 11+, deprecated in 31]
+ addU8(Short3): void  [API 11+, deprecated in 31]
+ addU8(Short4): void  [API 11+, deprecated in 31]
+ addU8(short): void  [API 11+, deprecated in 31]
+ align(int): void  [API 11+, deprecated in 31]
+ getData(): byte[]  [API 11+, deprecated in 31]
+ reset(): void  [API 11+, deprecated in 31]
+ reset(int): void  [API 11+, deprecated in 31]
+ skip(int): void  [API 11+, deprecated in 31]
+ subBoolean(): boolean  [API 18+, deprecated in 31]
+ subByte2(): Byte2  [API 18+, deprecated in 31]
+ subByte3(): Byte3  [API 18+, deprecated in 31]
+ subByte4(): Byte4  [API 18+, deprecated in 31]
+ subDouble2(): Double2  [API 18+, deprecated in 31]
+ subDouble3(): Double3  [API 18+, deprecated in 31]
+ subDouble4(): Double4  [API 18+, deprecated in 31]
+ subF32(): float  [API 18+, deprecated in 31]
+ subF64(): double  [API 18+, deprecated in 31]
+ subFloat2(): Float2  [API 18+, deprecated in 31]
+ subFloat3(): Float3  [API 18+, deprecated in 31]
+ subFloat4(): Float4  [API 18+, deprecated in 31]
+ subI16(): short  [API 18+, deprecated in 31]
+ subI32(): int  [API 18+, deprecated in 31]
+ subI64(): long  [API 18+, deprecated in 31]
+ subI8(): byte  [API 18+, deprecated in 31]
+ subInt2(): Int2  [API 18+, deprecated in 31]
+ subInt3(): Int3  [API 18+, deprecated in 31]
+ subInt4(): Int4  [API 18+, deprecated in 31]
+ subLong2(): Long2  [API 18+, deprecated in 31]
+ subLong3(): Long3  [API 18+, deprecated in 31]
+ subLong4(): Long4  [API 18+, deprecated in 31]
+ subMatrix2f(): Matrix2f  [API 18+, deprecated in 31]
+ subMatrix3f(): Matrix3f  [API 18+, deprecated in 31]
+ subMatrix4f(): Matrix4f  [API 18+, deprecated in 31]
+ subShort2(): Short2  [API 18+, deprecated in 31]
+ subShort3(): Short3  [API 18+, deprecated in 31]
+ subShort4(): Short4  [API 18+, deprecated in 31]
+ subalign(int): void  [API 18+, deprecated in 31]
```

## FileA3D — framework; API 11-17, removed in 18, deprecated in 16 (6 +, 0 *, 0 ~, 0 -)

```
+ createFromAsset(RenderScript, AssetManager, String): FileA3D  [API 11-17, removed in 18, deprecated in 16]
+ createFromFile(RenderScript, File): FileA3D  [API 11-17, removed in 18, deprecated in 16]
+ createFromFile(RenderScript, String): FileA3D  [API 11-17, removed in 18, deprecated in 16]
+ createFromResource(RenderScript, Resources, int): FileA3D  [API 11-17, removed in 18, deprecated in 16]
+ getIndexEntry(int): FileA3D.IndexEntry  [API 11-17, removed in 18, deprecated in 16]
+ getIndexEntryCount(): int  [API 11-17, removed in 18, deprecated in 16]
```

## FileA3D.EntryType — framework; API 11-17, removed in 18, deprecated in 16 (2 +, 0 *, 0 ~, 0 -)

```
+ valueOf(String): FileA3D.EntryType  [API 11-17, removed in 18]
+ values(): FileA3D.EntryType[]  [API 11-17, removed in 18]
```

## FileA3D.IndexEntry — framework; API 11-17, removed in 18, deprecated in 16 (4 +, 0 *, 0 ~, 0 -)

```
+ getEntryType(): FileA3D.EntryType  [API 11-17, removed in 18, deprecated in 16]
+ getMesh(): Mesh  [API 11-17, removed in 18, deprecated in 16]
+ getName(): String  [API 11-17, removed in 18, deprecated in 16]
+ getObject(): BaseObj  [API 11-17, removed in 18, deprecated in 16]
```

## Float2 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Float2()  [API 11+, deprecated in 31]
+ Float2(float, float)  [API 11+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
```

## Float3 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Float3()  [API 11+, deprecated in 31]
+ Float3(float, float, float)  [API 11+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
+ z [field]  [API 11+, deprecated in 31]
```

## Float4 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Float4()  [API 11+, deprecated in 31]
+ Float4(float, float, float, float)  [API 11+, deprecated in 31]
+ w [field]  [API 11+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
+ z [field]  [API 11+, deprecated in 31]
```

## Font — framework; API 11-17, removed in 18, deprecated in 16 (5 +, 0 *, 0 ~, 0 -)

```
+ create(RenderScript, Resources, String, Font.Style, float): Font  [API 11-17, removed in 18, deprecated in 16]
+ createFromAsset(RenderScript, Resources, String, float): Font  [API 11-17, removed in 18, deprecated in 16]
+ createFromFile(RenderScript, Resources, File, float): Font  [API 11-17, removed in 18, deprecated in 16]
+ createFromFile(RenderScript, Resources, String, float): Font  [API 11-17, removed in 18, deprecated in 16]
+ createFromResource(RenderScript, Resources, int, float): Font  [API 11-17, removed in 18, deprecated in 16]
```

## Font.Style — framework; API 11-17, removed in 18, deprecated in 16 (2 +, 0 *, 0 ~, 0 -)

```
+ valueOf(String): Font.Style  [API 11-17, removed in 18]
+ values(): Font.Style[]  [API 11-17, removed in 18]
```

## Int2 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Int2()  [API 11+, deprecated in 31]
+ Int2(int, int)  [API 14+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
```

## Int3 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Int3()  [API 11+, deprecated in 31]
+ Int3(int, int, int)  [API 14+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
+ z [field]  [API 11+, deprecated in 31]
```

## Int4 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Int4()  [API 11+, deprecated in 31]
+ Int4(int, int, int, int)  [API 14+, deprecated in 31]
+ w [field]  [API 11+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
+ z [field]  [API 11+, deprecated in 31]
```

## Long2 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Long2()  [API 11+, deprecated in 31]
+ Long2(long, long)  [API 14+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
```

## Long3 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Long3()  [API 11+, deprecated in 31]
+ Long3(long, long, long)  [API 14+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
+ z [field]  [API 11+, deprecated in 31]
```

## Long4 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Long4()  [API 11+, deprecated in 31]
+ Long4(long, long, long, long)  [API 14+, deprecated in 31]
+ w [field]  [API 11+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
+ z [field]  [API 11+, deprecated in 31]
```

## Matrix2f — framework; API 11+, deprecated in 31 (14 +, 0 *, 0 ~, 0 -)

```
+ Matrix2f()  [API 11+, deprecated in 31]
+ Matrix2f(float[])  [API 11+, deprecated in 31]
+ get(int, int): float  [API 11+, deprecated in 31]
+ getArray(): float[]  [API 11+, deprecated in 31]
+ load(Matrix2f): void  [API 11+, deprecated in 31]
+ loadIdentity(): void  [API 11+, deprecated in 31]
+ loadMultiply(Matrix2f, Matrix2f): void  [API 11+, deprecated in 31]
+ loadRotate(float): void  [API 11+, deprecated in 31]
+ loadScale(float, float): void  [API 11+, deprecated in 31]
+ multiply(Matrix2f): void  [API 11+, deprecated in 31]
+ rotate(float): void  [API 11+, deprecated in 31]
+ scale(float, float): void  [API 11+, deprecated in 31]
+ set(int, int, float): void  [API 11+, deprecated in 31]
+ transpose(): void  [API 11+, deprecated in 31]
```

## Matrix3f — framework; API 11+, deprecated in 31 (20 +, 0 *, 0 ~, 0 -)

```
+ Matrix3f()  [API 11+, deprecated in 31]
+ Matrix3f(float[])  [API 11+, deprecated in 31]
+ get(int, int): float  [API 11+, deprecated in 31]
+ getArray(): float[]  [API 11+, deprecated in 31]
+ load(Matrix3f): void  [API 11+, deprecated in 31]
+ loadIdentity(): void  [API 11+, deprecated in 31]
+ loadMultiply(Matrix3f, Matrix3f): void  [API 11+, deprecated in 31]
+ loadRotate(float): void  [API 11+, deprecated in 31]
+ loadRotate(float, float, float, float): void  [API 11+, deprecated in 31]
+ loadScale(float, float): void  [API 11+, deprecated in 31]
+ loadScale(float, float, float): void  [API 11+, deprecated in 31]
+ loadTranslate(float, float): void  [API 11+, deprecated in 31]
+ multiply(Matrix3f): void  [API 11+, deprecated in 31]
+ rotate(float): void  [API 11+, deprecated in 31]
+ rotate(float, float, float, float): void  [API 11+, deprecated in 31]
+ scale(float, float): void  [API 11+, deprecated in 31]
+ scale(float, float, float): void  [API 11+, deprecated in 31]
+ set(int, int, float): void  [API 11+, deprecated in 31]
+ translate(float, float): void  [API 11+, deprecated in 31]
+ transpose(): void  [API 11+, deprecated in 31]
```

## Matrix4f — framework; API 11+, deprecated in 31 (23 +, 0 *, 0 ~, 0 -)

```
+ Matrix4f()  [API 11+, deprecated in 31]
+ Matrix4f(float[])  [API 11+, deprecated in 31]
+ get(int, int): float  [API 11+, deprecated in 31]
+ getArray(): float[]  [API 11+, deprecated in 31]
+ inverse(): boolean  [API 11+, deprecated in 31]
+ inverseTranspose(): boolean  [API 11+, deprecated in 31]
+ load(Matrix4f): void  [API 11+, deprecated in 31]
+ loadFrustum(float, float, float, float, float, float): void  [API 11+, deprecated in 31]
+ loadIdentity(): void  [API 11+, deprecated in 31]
+ loadMultiply(Matrix4f, Matrix4f): void  [API 11+, deprecated in 31]
+ loadOrtho(float, float, float, float, float, float): void  [API 11+, deprecated in 31]
+ loadOrthoWindow(int, int): void  [API 11+, deprecated in 31]
+ loadPerspective(float, float, float, float): void  [API 11+, deprecated in 31]
+ loadProjectionNormalized(int, int): void  [API 11+, deprecated in 31]
+ loadRotate(float, float, float, float): void  [API 11+, deprecated in 31]
+ loadScale(float, float, float): void  [API 11+, deprecated in 31]
+ loadTranslate(float, float, float): void  [API 11+, deprecated in 31]
+ multiply(Matrix4f): void  [API 11+, deprecated in 31]
+ rotate(float, float, float, float): void  [API 11+, deprecated in 31]
+ scale(float, float, float): void  [API 11+, deprecated in 31]
+ set(int, int, float): void  [API 11+, deprecated in 31]
+ translate(float, float, float): void  [API 11+, deprecated in 31]
+ transpose(): void  [API 11+, deprecated in 31]
```

## Mesh — framework; API 11-17, removed in 18, deprecated in 16 (5 +, 0 *, 0 ~, 0 -)

```
+ getIndexSetAllocation(int): Allocation  [API 11-17, removed in 18, deprecated in 16]
+ getPrimitive(int): Mesh.Primitive  [API 11-17, removed in 18, deprecated in 16]
+ getPrimitiveCount(): int  [API 11-17, removed in 18, deprecated in 16]
+ getVertexAllocation(int): Allocation  [API 11-17, removed in 18, deprecated in 16]
+ getVertexAllocationCount(): int  [API 11-17, removed in 18, deprecated in 16]
```

## Mesh.AllocationBuilder — framework; API 11-17, removed in 18, deprecated in 16 (7 +, 0 *, 0 ~, 0 -)

```
+ AllocationBuilder(RenderScript)  [API 11-17, removed in 18, deprecated in 16]
+ addIndexSetAllocation(Allocation, Mesh.Primitive): Mesh.AllocationBuilder  [API 11-17, removed in 18, deprecated in 16]
+ addIndexSetType(Mesh.Primitive): Mesh.AllocationBuilder  [API 11-17, removed in 18, deprecated in 16]
+ addVertexAllocation(Allocation): Mesh.AllocationBuilder  [API 11-17, removed in 18, deprecated in 16]
+ create(): Mesh  [API 11-17, removed in 18, deprecated in 16]
+ getCurrentIndexSetIndex(): int  [API 11-17, removed in 18, deprecated in 16]
+ getCurrentVertexTypeIndex(): int  [API 11-17, removed in 18, deprecated in 16]
```

## Mesh.Builder — framework; API 11-17, removed in 18, deprecated in 16 (9 +, 0 *, 0 ~, 0 -)

```
+ Builder(RenderScript, int)  [API 11-17, removed in 18, deprecated in 16]
+ addIndexSetType(Element, int, Mesh.Primitive): Mesh.Builder  [API 11-17, removed in 18, deprecated in 16]
+ addIndexSetType(Mesh.Primitive): Mesh.Builder  [API 11-17, removed in 18, deprecated in 16]
+ addIndexSetType(Type, Mesh.Primitive): Mesh.Builder  [API 11-17, removed in 18, deprecated in 16]
+ addVertexType(Element, int): Mesh.Builder  [API 11-17, removed in 18, deprecated in 16]
+ addVertexType(Type): Mesh.Builder  [API 11-17, removed in 18, deprecated in 16]
+ create(): Mesh  [API 11-17, removed in 18, deprecated in 16]
+ getCurrentIndexSetIndex(): int  [API 11-17, removed in 18, deprecated in 16]
+ getCurrentVertexTypeIndex(): int  [API 11-17, removed in 18, deprecated in 16]
```

## Mesh.Primitive — framework; API 11-17, removed in 18, deprecated in 16 (2 +, 0 *, 0 ~, 0 -)

```
+ valueOf(String): Mesh.Primitive  [API 11-17, removed in 18]
+ values(): Mesh.Primitive[]  [API 11-17, removed in 18]
```

## Mesh.TriangleMeshBuilder — framework; API 11-17, removed in 18, deprecated in 16 (8 +, 0 *, 0 ~, 0 -)

```
+ TriangleMeshBuilder(RenderScript, int, int)  [API 11-17, removed in 18, deprecated in 16]
+ addTriangle(int, int, int): Mesh.TriangleMeshBuilder  [API 11-17, removed in 18, deprecated in 16]
+ addVertex(float, float): Mesh.TriangleMeshBuilder  [API 11-17, removed in 18, deprecated in 16]
+ addVertex(float, float, float): Mesh.TriangleMeshBuilder  [API 11-17, removed in 18, deprecated in 16]
+ create(boolean): Mesh  [API 11-17, removed in 18, deprecated in 16]
+ setColor(float, float, float, float): Mesh.TriangleMeshBuilder  [API 11-17, removed in 18, deprecated in 16]
+ setNormal(float, float, float): Mesh.TriangleMeshBuilder  [API 11-17, removed in 18, deprecated in 16]
+ setTexture(float, float): Mesh.TriangleMeshBuilder  [API 11-17, removed in 18, deprecated in 16]
```

## Program — framework; API 11-17, removed in 18 (8 +, 0 *, 0 ~, 0 -)

```
+ bindConstants(Allocation, int): void  [API 11-17, removed in 18]
+ bindSampler(Sampler, int): void  [API 11-17, removed in 18]
+ bindTexture(Allocation, int): void  [API 11-17, removed in 18]
+ getConstant(int): Type  [API 16-17, removed in 18]
+ getConstantCount(): int  [API 16-17, removed in 18]
+ getTextureCount(): int  [API 16-17, removed in 18]
+ getTextureName(int): String  [API 16-17, removed in 18]
+ getTextureType(int): Program.TextureType  [API 16-17, removed in 18]
```

## Program.BaseProgramBuilder — framework; API 11-17, removed in 18 (9 +, 0 *, 0 ~, 0 -)

```
+ BaseProgramBuilder(RenderScript)  [API 11-17, removed in 18]
+ addConstant(Type): Program.BaseProgramBuilder  [API 11-17, removed in 18]
+ addTexture(Program.TextureType): Program.BaseProgramBuilder  [API 11-17, removed in 18]
+ addTexture(Program.TextureType, String): Program.BaseProgramBuilder  [API 16-17, removed in 18]
+ getCurrentConstantIndex(): int  [API 11-17, removed in 18]
+ getCurrentTextureIndex(): int  [API 11-17, removed in 18]
+ initProgram(Program): void  [API 11-17, removed in 18]
+ setShader(Resources, int): Program.BaseProgramBuilder  [API 11-17, removed in 18]
+ setShader(String): Program.BaseProgramBuilder  [API 11-17, removed in 18]
```

## Program.TextureType — framework; API 11-17, removed in 18 (2 +, 0 *, 0 ~, 0 -)

```
+ valueOf(String): Program.TextureType  [API 11-17, removed in 18]
+ values(): Program.TextureType[]  [API 11-17, removed in 18]
```

## ProgramFragment — framework; API 11-17, removed in 18, deprecated in 16 (0 +, 0 *, 0 ~, 0 -)

## ProgramFragment.Builder — framework; API 11-17, removed in 18, deprecated in 16 (2 +, 0 *, 0 ~, 0 -)

```
+ Builder(RenderScript)  [API 11-17, removed in 18, deprecated in 16]
+ create(): ProgramFragment  [API 11-17, removed in 18, deprecated in 16]
```

## ProgramFragmentFixedFunction — framework; API 11-17, removed in 18, deprecated in 16 (0 +, 0 *, 0 ~, 0 -)

## ProgramFragmentFixedFunction.Builder — framework; API 11-17, removed in 18, deprecated in 16 (5 +, 0 *, 0 ~, 0 -)

```
+ Builder(RenderScript)  [API 11-17, removed in 18, deprecated in 16]
+ create(): ProgramFragmentFixedFunction  [API 11-17, removed in 18, deprecated in 16]
+ setPointSpriteTexCoordinateReplacement(boolean): ProgramFragmentFixedFunction.Builder  [API 11-17, removed in 18, deprecated in 16]
+ setTexture(ProgramFragmentFixedFunction.Builder.EnvMode, ProgramFragmentFixedFunction.Builder.Format, int): ProgramFragmentFixedFunction.Builder  [API 11-17, removed in 18, deprecated in 16]
+ setVaryingColor(boolean): ProgramFragmentFixedFunction.Builder  [API 11-17, removed in 18, deprecated in 16]
```

## ProgramFragmentFixedFunction.Builder.EnvMode — framework; API 11-17, removed in 18, deprecated in 16 (2 +, 0 *, 0 ~, 0 -)

```
+ valueOf(String): ProgramFragmentFixedFunction.Builder.EnvMode  [API 11-17, removed in 18]
+ values(): ProgramFragmentFixedFunction.Builder.EnvMode[]  [API 11-17, removed in 18]
```

## ProgramFragmentFixedFunction.Builder.Format — framework; API 11-17, removed in 18, deprecated in 16 (2 +, 0 *, 0 ~, 0 -)

```
+ valueOf(String): ProgramFragmentFixedFunction.Builder.Format  [API 11-17, removed in 18]
+ values(): ProgramFragmentFixedFunction.Builder.Format[]  [API 11-17, removed in 18]
```

## ProgramRaster — framework; API 11-17, removed in 18, deprecated in 16 (5 +, 0 *, 0 ~, 0 -)

```
+ CULL_BACK(RenderScript): ProgramRaster  [API 11-17, removed in 18, deprecated in 16]
+ CULL_FRONT(RenderScript): ProgramRaster  [API 11-17, removed in 18, deprecated in 16]
+ CULL_NONE(RenderScript): ProgramRaster  [API 11-17, removed in 18, deprecated in 16]
+ getCullMode(): ProgramRaster.CullMode  [API 16-17, removed in 18, deprecated in 16]
+ isPointSpriteEnabled(): boolean  [API 16-17, removed in 18, deprecated in 16]
```

## ProgramRaster.Builder — framework; API 11-17, removed in 18, deprecated in 16 (4 +, 0 *, 0 ~, 0 -)

```
+ Builder(RenderScript)  [API 11-17, removed in 18, deprecated in 16]
+ create(): ProgramRaster  [API 11-17, removed in 18, deprecated in 16]
+ setCullMode(ProgramRaster.CullMode): ProgramRaster.Builder  [API 11-17, removed in 18, deprecated in 16]
+ setPointSpriteEnabled(boolean): ProgramRaster.Builder  [API 11-17, removed in 18, deprecated in 16]
```

## ProgramRaster.CullMode — framework; API 11-17, removed in 18, deprecated in 16 (2 +, 0 *, 0 ~, 0 -)

```
+ valueOf(String): ProgramRaster.CullMode  [API 11-17, removed in 18]
+ values(): ProgramRaster.CullMode[]  [API 11-17, removed in 18]
```

## ProgramStore — framework; API 11-17, removed in 18 (13 +, 0 *, 0 ~, 0 -)

```
+ BLEND_ALPHA_DEPTH_NONE(RenderScript): ProgramStore  [API 11-17, removed in 18]
+ BLEND_ALPHA_DEPTH_TEST(RenderScript): ProgramStore  [API 11-17, removed in 18]
+ BLEND_NONE_DEPTH_NONE(RenderScript): ProgramStore  [API 11-17, removed in 18]
+ BLEND_NONE_DEPTH_TEST(RenderScript): ProgramStore  [API 11-17, removed in 18]
+ getBlendDstFunc(): ProgramStore.BlendDstFunc  [API 16-17, removed in 18]
+ getBlendSrcFunc(): ProgramStore.BlendSrcFunc  [API 16-17, removed in 18]
+ getDepthFunc(): ProgramStore.DepthFunc  [API 16-17, removed in 18]
+ isColorMaskAlphaEnabled(): boolean  [API 16-17, removed in 18]
+ isColorMaskBlueEnabled(): boolean  [API 16-17, removed in 18]
+ isColorMaskGreenEnabled(): boolean  [API 16-17, removed in 18]
+ isColorMaskRedEnabled(): boolean  [API 16-17, removed in 18]
+ isDepthMaskEnabled(): boolean  [API 16-17, removed in 18]
+ isDitherEnabled(): boolean  [API 16-17, removed in 18]
```

## ProgramStore.BlendDstFunc — framework; API 11-17, removed in 18 (2 +, 0 *, 0 ~, 0 -)

```
+ valueOf(String): ProgramStore.BlendDstFunc  [API 11-17, removed in 18]
+ values(): ProgramStore.BlendDstFunc[]  [API 11-17, removed in 18]
```

## ProgramStore.BlendSrcFunc — framework; API 11-17, removed in 18 (2 +, 0 *, 0 ~, 0 -)

```
+ valueOf(String): ProgramStore.BlendSrcFunc  [API 11-17, removed in 18]
+ values(): ProgramStore.BlendSrcFunc[]  [API 11-17, removed in 18]
```

## ProgramStore.Builder — framework; API 11-17, removed in 18 (7 +, 0 *, 0 ~, 0 -)

```
+ Builder(RenderScript)  [API 11-17, removed in 18]
+ create(): ProgramStore  [API 11-17, removed in 18]
+ setBlendFunc(ProgramStore.BlendSrcFunc, ProgramStore.BlendDstFunc): ProgramStore.Builder  [API 11-17, removed in 18]
+ setColorMaskEnabled(boolean, boolean, boolean, boolean): ProgramStore.Builder  [API 11-17, removed in 18]
+ setDepthFunc(ProgramStore.DepthFunc): ProgramStore.Builder  [API 11-17, removed in 18]
+ setDepthMaskEnabled(boolean): ProgramStore.Builder  [API 11-17, removed in 18]
+ setDitherEnabled(boolean): ProgramStore.Builder  [API 11-17, removed in 18]
```

## ProgramStore.DepthFunc — framework; API 11-17, removed in 18 (2 +, 0 *, 0 ~, 0 -)

```
+ valueOf(String): ProgramStore.DepthFunc  [API 11-17, removed in 18]
+ values(): ProgramStore.DepthFunc[]  [API 11-17, removed in 18]
```

## ProgramVertex — framework; API 11-17, removed in 18, deprecated in 16 (2 +, 0 *, 0 ~, 0 -)

```
+ getInput(int): Element  [API 16-17, removed in 18, deprecated in 16]
+ getInputCount(): int  [API 16-17, removed in 18, deprecated in 16]
```

## ProgramVertex.Builder — framework; API 11-17, removed in 18, deprecated in 16 (3 +, 0 *, 0 ~, 0 -)

```
+ Builder(RenderScript)  [API 11-17, removed in 18, deprecated in 16]
+ addInput(Element): ProgramVertex.Builder  [API 11-17, removed in 18, deprecated in 16]
+ create(): ProgramVertex  [API 11-17, removed in 18, deprecated in 16]
```

## ProgramVertexFixedFunction — framework; API 11-17, removed in 18, deprecated in 16 (1 +, 0 *, 0 ~, 0 -)

```
+ bindConstants(ProgramVertexFixedFunction.Constants): void  [API 11-17, removed in 18, deprecated in 16]
```

## ProgramVertexFixedFunction.Builder — framework; API 11-17, removed in 18, deprecated in 16 (3 +, 0 *, 0 ~, 0 -)

```
+ Builder(RenderScript)  [API 11-17, removed in 18, deprecated in 16]
+ create(): ProgramVertexFixedFunction  [API 11-17, removed in 18, deprecated in 16]
+ setTextureMatrixEnable(boolean): ProgramVertexFixedFunction.Builder  [API 11-17, removed in 18, deprecated in 16]
```

## ProgramVertexFixedFunction.Constants — framework; API 11-17, removed in 18, deprecated in 16 (5 +, 0 *, 0 ~, 0 -)

```
+ Constants(RenderScript)  [API 11-17, removed in 18, deprecated in 16]
+ destroy(): void  [API 11-17, removed in 18, deprecated in 16]
+ setModelview(Matrix4f): void  [API 11-17, removed in 18, deprecated in 16]
+ setProjection(Matrix4f): void  [API 11-17, removed in 18, deprecated in 16]
+ setTexture(Matrix4f): void  [API 11-17, removed in 18, deprecated in 16]
```

## RSDriverException — framework; API 11+, deprecated in 31 (1 +, 0 *, 0 ~, 0 -)

```
+ RSDriverException(String)  [API 11+, deprecated in 31]
```

## RSIllegalArgumentException — framework; API 11+, deprecated in 31 (1 +, 0 *, 0 ~, 0 -)

```
+ RSIllegalArgumentException(String)  [API 11+, deprecated in 31]
```

## RSInvalidStateException — framework; API 11+, deprecated in 31 (1 +, 0 *, 0 ~, 0 -)

```
+ RSInvalidStateException(String)  [API 11+, deprecated in 31]
```

## RSRuntimeException — framework; API 11+, deprecated in 31 (1 +, 0 *, 0 ~, 0 -)

```
+ RSRuntimeException(String)  [API 11+, deprecated in 31]
```

## RSSurfaceView — framework; API 11-17, removed in 18, deprecated in 16 (8 +, 0 *, 0 ~, 0 -)

```
+ RSSurfaceView(Context)  [API 11-17, removed in 18, deprecated in 16]
+ RSSurfaceView(Context, AttributeSet)  [API 11-17, removed in 18, deprecated in 16]
+ createRenderScriptGL(RenderScriptGL.SurfaceConfig): RenderScriptGL  [API 11-17, removed in 18, deprecated in 16]
+ destroyRenderScriptGL(): void  [API 11-17, removed in 18, deprecated in 16]
+ getRenderScriptGL(): RenderScriptGL  [API 11-17, removed in 18, deprecated in 16]
+ pause(): void  [API 11-17, removed in 18, deprecated in 16]
+ resume(): void  [API 11-17, removed in 18, deprecated in 16]
+ setRenderScriptGL(RenderScriptGL): void  [API 11-17, removed in 18, deprecated in 16]
```

## RSTextureView — framework; API 14-17, removed in 18, deprecated in 16 (8 +, 0 *, 0 ~, 0 -)

```
+ RSTextureView(Context)  [API 14-17, removed in 18, deprecated in 16]
+ RSTextureView(Context, AttributeSet)  [API 14-17, removed in 18, deprecated in 16]
+ createRenderScriptGL(RenderScriptGL.SurfaceConfig): RenderScriptGL  [API 14-17, removed in 18, deprecated in 16]
+ destroyRenderScriptGL(): void  [API 14-17, removed in 18, deprecated in 16]
+ getRenderScriptGL(): RenderScriptGL  [API 14-17, removed in 18, deprecated in 16]
+ pause(): void  [API 14-17, removed in 18, deprecated in 16]
+ resume(): void  [API 14-17, removed in 18, deprecated in 16]
+ setRenderScriptGL(RenderScriptGL): void  [API 14-17, removed in 18, deprecated in 16]
```

## RenderScript — framework; API 11+, deprecated in 31 (16 +, 0 *, 1 ~, 0 -)

```
+ contextDump(): void  [API 11+, deprecated in 31]
+ create(Context): RenderScript [static]  [API 11+, deprecated in 31]
+ create(Context, RenderScript.ContextType): RenderScript [static]  [API 18+, deprecated in 31]
+ create(Context, RenderScript.ContextType, int): RenderScript [static]  [API 21+, deprecated in 31]
+ createMultiContext(Context, RenderScript.ContextType, int, int): RenderScript [static]  [API 23+, deprecated in 31]
+ destroy(): void  [API 11+, deprecated in 31]
+ finalize(): void  [API 11+]
+ finish(): void  [API 11+, deprecated in 31]
+ getApplicationContext(): Context  [API 11+, deprecated in 31]
+ getErrorHandler(): RenderScript.RSErrorHandler  [API 11+, deprecated in 31]
+ getMessageHandler(): RenderScript.RSMessageHandler  [API 11+, deprecated in 31]
~ getMinorVersion(): long [static]  [API 23+, deprecated in 31]
+ releaseAllContexts(): void [static]  [API 23+, deprecated in 31]
+ sendMessage(int, int[]): void  [API 18+, deprecated in 31]
+ setErrorHandler(RenderScript.RSErrorHandler): void  [API 11+, deprecated in 31]
+ setMessageHandler(RenderScript.RSMessageHandler): void  [API 11+, deprecated in 31]
+ setPriority(RenderScript.Priority): void  [API 11+, deprecated in 31]
```

## RenderScript.ContextType — framework; API 18+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ DEBUG [field]  [API 18+, deprecated in 31]
+ NORMAL [field]  [API 18+, deprecated in 31]
+ PROFILE [field]  [API 18+, deprecated in 31]
+ valueOf(String): RenderScript.ContextType [static]  [API 18+]
+ values(): RenderScript.ContextType[] [static]  [API 18+]
```

## RenderScript.Priority — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ LOW [field]  [API 11+, deprecated in 31]
+ NORMAL [field]  [API 11+, deprecated in 31]
+ valueOf(String): RenderScript.Priority [static]  [API 11+]
+ values(): RenderScript.Priority[] [static]  [API 11+]
```

## RenderScript.RSErrorHandler — framework; API 11+, deprecated in 31 (1 +, 0 *, 1 ~, 0 -)

```
+ RSErrorHandler()  [API 11+, deprecated in 31]
+ mErrorMessage [field]  [API 11+, deprecated in 31]
+ mErrorNum [field]  [API 11+, deprecated in 31]
~ run(): void  [API 11+]
```

## RenderScript.RSMessageHandler — framework; API 11+, deprecated in 31 (1 +, 0 *, 1 ~, 0 -)

```
+ RSMessageHandler()  [API 11+, deprecated in 31]
+ mData [field]  [API 11+, deprecated in 31]
+ mID [field]  [API 11+, deprecated in 31]
+ mLength [field]  [API 11+, deprecated in 31]
~ run(): void  [API 11+]
```

## RenderScriptGL — framework; API 11-17, removed in 18, deprecated in 16 (12 +, 0 *, 0 ~, 0 -)

```
+ RenderScriptGL(Context, RenderScriptGL.SurfaceConfig)  [API 11-17, removed in 18, deprecated in 16]
+ bindProgramFragment(ProgramFragment): void  [API 11-17, removed in 18, deprecated in 16]
+ bindProgramRaster(ProgramRaster): void  [API 11-17, removed in 18, deprecated in 16]
+ bindProgramStore(ProgramStore): void  [API 11-17, removed in 18, deprecated in 16]
+ bindProgramVertex(ProgramVertex): void  [API 11-17, removed in 18, deprecated in 16]
+ bindRootScript(Script): void  [API 11-17, removed in 18, deprecated in 16]
+ getHeight(): int  [API 11-17, removed in 18, deprecated in 16]
+ getWidth(): int  [API 11-17, removed in 18, deprecated in 16]
+ pause(): void  [API 11-17, removed in 18, deprecated in 16]
+ resume(): void  [API 11-17, removed in 18, deprecated in 16]
+ setSurface(SurfaceHolder, int, int): void  [API 11-17, removed in 18, deprecated in 16]
+ setSurfaceTexture(SurfaceTexture, int, int): void  [API 14-17, removed in 18, deprecated in 16]
```

## RenderScriptGL.SurfaceConfig — framework; API 11-17, removed in 18, deprecated in 16 (6 +, 0 *, 0 ~, 0 -)

```
+ SurfaceConfig()  [API 11-17, removed in 18, deprecated in 16]
+ SurfaceConfig(RenderScriptGL.SurfaceConfig)  [API 11-17, removed in 18, deprecated in 16]
+ setAlpha(int, int): void  [API 11-17, removed in 18, deprecated in 16]
+ setColor(int, int): void  [API 11-17, removed in 18, deprecated in 16]
+ setDepth(int, int): void  [API 11-17, removed in 18, deprecated in 16]
+ setSamples(int, int, float): void  [API 11-17, removed in 18, deprecated in 16]
```

## Sampler — framework; API 11+, deprecated in 31 (14 +, 0 *, 0 ~, 0 -)

```
+ CLAMP_LINEAR(RenderScript): Sampler [static]  [API 11+, deprecated in 31]
+ CLAMP_LINEAR_MIP_LINEAR(RenderScript): Sampler [static]  [API 11+, deprecated in 31]
+ CLAMP_NEAREST(RenderScript): Sampler [static]  [API 11+, deprecated in 31]
+ MIRRORED_REPEAT_LINEAR(RenderScript): Sampler [static]  [API 18+, deprecated in 31]
+ MIRRORED_REPEAT_LINEAR_MIP_LINEAR(RenderScript): Sampler [static]  [API 18+, deprecated in 31]
+ MIRRORED_REPEAT_NEAREST(RenderScript): Sampler [static]  [API 18+, deprecated in 31]
+ WRAP_LINEAR(RenderScript): Sampler [static]  [API 11+, deprecated in 31]
+ WRAP_LINEAR_MIP_LINEAR(RenderScript): Sampler [static]  [API 11+, deprecated in 31]
+ WRAP_NEAREST(RenderScript): Sampler [static]  [API 11+, deprecated in 31]
+ getAnisotropy(): float  [API 16+, deprecated in 31]
+ getMagnification(): Sampler.Value  [API 16+, deprecated in 31]
+ getMinification(): Sampler.Value  [API 16+, deprecated in 31]
+ getWrapS(): Sampler.Value  [API 16+, deprecated in 31]
+ getWrapT(): Sampler.Value  [API 16+, deprecated in 31]
```

## Sampler.Builder — framework; API 11+, deprecated in 31 (7 +, 0 *, 0 ~, 0 -)

```
+ Builder(RenderScript)  [API 11+, deprecated in 31]
+ create(): Sampler  [API 11+, deprecated in 31]
+ setAnisotropy(float): void  [API 11+, deprecated in 31]
+ setMagnification(Sampler.Value): void  [API 11+, deprecated in 31]
+ setMinification(Sampler.Value): void  [API 11+, deprecated in 31]
+ setWrapS(Sampler.Value): void  [API 11+, deprecated in 31]
+ setWrapT(Sampler.Value): void  [API 11+, deprecated in 31]
```

## Sampler.Value — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ CLAMP [field]  [API 11+, deprecated in 31]
+ LINEAR [field]  [API 11+, deprecated in 31]
+ LINEAR_MIP_LINEAR [field]  [API 11+, deprecated in 31]
+ LINEAR_MIP_NEAREST [field]  [API 11+, deprecated in 31]
+ MIRRORED_REPEAT [field]  [API 18+, deprecated in 31]
+ NEAREST [field]  [API 11+, deprecated in 31]
+ WRAP [field]  [API 11+, deprecated in 31]
+ valueOf(String): Sampler.Value [static]  [API 11+]
+ values(): Sampler.Value[] [static]  [API 11+]
```

## Script — framework; API 11+, deprecated in 31 (26 +, 0 *, 0 ~, 0 -)

```
+ bindAllocation(Allocation, int): void  [API 11+, deprecated in 31]
+ createFieldID(int, Element): Script.FieldID  [API 17+, deprecated in 31]
+ createInvokeID(int): Script.InvokeID  [API 23+, deprecated in 31]
+ createKernelID(int, int, Element, Element): Script.KernelID  [API 17+, deprecated in 31]
+ forEach(int, Allocation, Allocation, FieldPacker): void  [API 14+, deprecated in 31]
+ forEach(int, Allocation, Allocation, FieldPacker, Script.LaunchOptions): void  [API 18+, deprecated in 31]
+ forEach(int, Allocation[], Allocation, FieldPacker): void  [API 23+, deprecated in 31]
+ forEach(int, Allocation[], Allocation, FieldPacker, Script.LaunchOptions): void  [API 23+, deprecated in 31]
+ getVarB(int): boolean  [API 18+, deprecated in 31]
+ getVarD(int): double  [API 18+, deprecated in 31]
+ getVarF(int): float  [API 18+, deprecated in 31]
+ getVarI(int): int  [API 18+, deprecated in 31]
+ getVarJ(int): long  [API 18+, deprecated in 31]
+ getVarV(int, FieldPacker): void  [API 18+, deprecated in 31]
+ invoke(int): void  [API 11+, deprecated in 31]
+ invoke(int, FieldPacker): void  [API 11+, deprecated in 31]
+ reduce(int, Allocation[], Allocation, Script.LaunchOptions): void  [API 24+, deprecated in 31]
+ setTimeZone(String): void  [API 11+, deprecated in 31]
+ setVar(int, BaseObj): void  [API 11+, deprecated in 31]
+ setVar(int, FieldPacker): void  [API 11+, deprecated in 31]
+ setVar(int, FieldPacker, Element, int[]): void  [API 16+, deprecated in 31]
+ setVar(int, boolean): void  [API 11+, deprecated in 31]
+ setVar(int, double): void  [API 11+, deprecated in 31]
+ setVar(int, float): void  [API 11+, deprecated in 31]
+ setVar(int, int): void  [API 11+, deprecated in 31]
+ setVar(int, long): void  [API 11+, deprecated in 31]
```

## Script.Builder — framework; API 11+, deprecated in 31 (0 +, 0 *, 0 ~, 0 -)

## Script.FieldBase — framework; API 11+, deprecated in 31 (6 +, 0 *, 1 ~, 0 -)

```
+ FieldBase()  [API 11+, deprecated in 31]
+ getAllocation(): Allocation  [API 11+, deprecated in 31]
+ getElement(): Element  [API 11+, deprecated in 31]
+ getType(): Type  [API 11+, deprecated in 31]
+ init(RenderScript, int): void  [API 11+, deprecated in 31]
+ init(RenderScript, int, int): void  [API 11+, deprecated in 31]
+ mAllocation [field]  [API 11+, deprecated in 31]
+ mElement [field]  [API 11+, deprecated in 31]
~ updateAllocation(): void  [API 11+, deprecated in 31]
```

## Script.FieldID — framework; API 17+, deprecated in 31 (0 +, 0 *, 0 ~, 0 -)

## Script.InvokeID — framework; API 23+, deprecated in 31 (0 +, 0 *, 0 ~, 0 -)

## Script.KernelID — framework; API 17+, deprecated in 31 (0 +, 0 *, 0 ~, 0 -)

## Script.LaunchOptions — framework; API 18+, deprecated in 31 (10 +, 0 *, 0 ~, 0 -)

```
+ LaunchOptions()  [API 18+, deprecated in 31]
+ getXEnd(): int  [API 18+, deprecated in 31]
+ getXStart(): int  [API 18+, deprecated in 31]
+ getYEnd(): int  [API 18+, deprecated in 31]
+ getYStart(): int  [API 18+, deprecated in 31]
+ getZEnd(): int  [API 18+, deprecated in 31]
+ getZStart(): int  [API 18+, deprecated in 31]
+ setX(int, int): Script.LaunchOptions  [API 18+, deprecated in 31]
+ setY(int, int): Script.LaunchOptions  [API 18+, deprecated in 31]
+ setZ(int, int): Script.LaunchOptions  [API 18+, deprecated in 31]
```

## ScriptC — framework; API 11+, deprecated in 31 (4 +, 0 *, 0 ~, 0 -)

```
+ ScriptC(RenderScript, Resources, int)  [API 11+, deprecated in 31]
+ ScriptC(RenderScript, String, byte[], byte[])  [API 21+, deprecated in 31]
+ ScriptC(int, RenderScript)  [API 11+, deprecated in 31]
+ ScriptC(long, RenderScript)  [API 21+, deprecated in 31]
```

## ScriptGroup — framework; API 17+, deprecated in 31 (5 +, 0 *, 0 ~, 0 -)

```
+ destroy(): void  [API 17+]
+ execute(): void  [API 17+, deprecated in 23]
+ execute(Object[]): Object[]  [API 23+, deprecated in 31]
+ setInput(Script.KernelID, Allocation): void  [API 17+, deprecated in 23]
+ setOutput(Script.KernelID, Allocation): void  [API 17+, deprecated in 23]
```

## ScriptGroup.Binding — framework; API 23+, deprecated in 31 (1 +, 0 *, 0 ~, 0 -)

```
+ Binding(Script.FieldID, Object)  [API 23+, deprecated in 31]
```

## ScriptGroup.Builder — framework; API 17+, deprecated in 23 (5 +, 0 *, 0 ~, 0 -)

```
+ Builder(RenderScript)  [API 17+, deprecated in 29]
+ addConnection(Type, Script.KernelID, Script.FieldID): ScriptGroup.Builder  [API 17+, deprecated in 29]
+ addConnection(Type, Script.KernelID, Script.KernelID): ScriptGroup.Builder  [API 17+, deprecated in 29]
+ addKernel(Script.KernelID): ScriptGroup.Builder  [API 17+, deprecated in 29]
+ create(): ScriptGroup  [API 17+, deprecated in 29]
```

## ScriptGroup.Builder2 — framework; API 23+, deprecated in 31 (5 +, 0 *, 0 ~, 0 -)

```
+ Builder2(RenderScript)  [API 23+, deprecated in 31]
+ addInput(): ScriptGroup.Input  [API 23+, deprecated in 31]
+ addInvoke(Script.InvokeID, Object[]): ScriptGroup.Closure  [API 23+, deprecated in 31]
+ addKernel(Script.KernelID, Type, Object[]): ScriptGroup.Closure  [API 23+, deprecated in 31]
+ create(String, ScriptGroup.Future[]): ScriptGroup  [API 23+, deprecated in 31]
```

## ScriptGroup.Closure — framework; API 23+, deprecated in 31 (4 +, 0 *, 0 ~, 0 -)

```
+ destroy(): void  [API 23+]
+ finalize(): void  [API 23+]
+ getGlobal(Script.FieldID): ScriptGroup.Future  [API 23+, deprecated in 31]
+ getReturn(): ScriptGroup.Future  [API 23+, deprecated in 31]
```

## ScriptGroup.Future — framework; API 23+, deprecated in 31 (0 +, 0 *, 0 ~, 0 -)

## ScriptGroup.Input — framework; API 23+, deprecated in 31 (0 +, 0 *, 0 ~, 0 -)

## ScriptIntrinsic — framework; API 17+, deprecated in 31 (0 +, 0 *, 0 ~, 0 -)

## ScriptIntrinsic3DLUT — framework; API 18+, deprecated in 31 (5 +, 0 *, 0 ~, 0 -)

```
+ create(RenderScript, Element): ScriptIntrinsic3DLUT [static]  [API 18+, deprecated in 31]
+ forEach(Allocation, Allocation): void  [API 18+, deprecated in 31]
+ forEach(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ getKernelID(): Script.KernelID  [API 18+, deprecated in 31]
+ setLUT(Allocation): void  [API 18+, deprecated in 31]
```

## ScriptIntrinsicBLAS — framework; API 23+, deprecated in 31 (98 +, 0 *, 0 ~, 0 -)

```
+ BNNM(Allocation, int, Allocation, int, Allocation, int, int): void  [API 23+, deprecated in 31]
+ CGBMV(int, int, int, Float2, Allocation, Allocation, int, Float2, Allocation, int): void  [API 23+, deprecated in 31]
+ CGEMM(int, int, Float2, Allocation, Allocation, Float2, Allocation): void  [API 23+, deprecated in 31]
+ CGEMV(int, Float2, Allocation, Allocation, int, Float2, Allocation, int): void  [API 23+, deprecated in 31]
+ CGERC(Float2, Allocation, int, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ CGERU(Float2, Allocation, int, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ CHBMV(int, int, Float2, Allocation, Allocation, int, Float2, Allocation, int): void  [API 23+, deprecated in 31]
+ CHEMM(int, int, Float2, Allocation, Allocation, Float2, Allocation): void  [API 23+, deprecated in 31]
+ CHEMV(int, Float2, Allocation, Allocation, int, Float2, Allocation, int): void  [API 23+, deprecated in 31]
+ CHER(int, float, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ CHER2(int, Float2, Allocation, int, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ CHER2K(int, int, Float2, Allocation, Allocation, float, Allocation): void  [API 23+, deprecated in 31]
+ CHERK(int, int, float, Allocation, float, Allocation): void  [API 23+, deprecated in 31]
+ CHPMV(int, Float2, Allocation, Allocation, int, Float2, Allocation, int): void  [API 23+, deprecated in 31]
+ CHPR(int, float, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ CHPR2(int, Float2, Allocation, int, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ CSYMM(int, int, Float2, Allocation, Allocation, Float2, Allocation): void  [API 23+, deprecated in 31]
+ CSYR2K(int, int, Float2, Allocation, Allocation, Float2, Allocation): void  [API 23+, deprecated in 31]
+ CSYRK(int, int, Float2, Allocation, Float2, Allocation): void  [API 23+, deprecated in 31]
+ CTBMV(int, int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ CTBSV(int, int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ CTPMV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ CTPSV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ CTRMM(int, int, int, int, Float2, Allocation, Allocation): void  [API 23+, deprecated in 31]
+ CTRMV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ CTRSM(int, int, int, int, Float2, Allocation, Allocation): void  [API 23+, deprecated in 31]
+ CTRSV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ DGBMV(int, int, int, double, Allocation, Allocation, int, double, Allocation, int): void  [API 23+, deprecated in 31]
+ DGEMM(int, int, double, Allocation, Allocation, double, Allocation): void  [API 23+, deprecated in 31]
+ DGEMV(int, double, Allocation, Allocation, int, double, Allocation, int): void  [API 23+, deprecated in 31]
+ DGER(double, Allocation, int, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ DSBMV(int, int, double, Allocation, Allocation, int, double, Allocation, int): void  [API 23+, deprecated in 31]
+ DSPMV(int, double, Allocation, Allocation, int, double, Allocation, int): void  [API 23+, deprecated in 31]
+ DSPR(int, double, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ DSPR2(int, double, Allocation, int, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ DSYMM(int, int, double, Allocation, Allocation, double, Allocation): void  [API 23+, deprecated in 31]
+ DSYMV(int, double, Allocation, Allocation, int, double, Allocation, int): void  [API 23+, deprecated in 31]
+ DSYR(int, double, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ DSYR2(int, double, Allocation, int, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ DSYR2K(int, int, double, Allocation, Allocation, double, Allocation): void  [API 23+, deprecated in 31]
+ DSYRK(int, int, double, Allocation, double, Allocation): void  [API 23+, deprecated in 31]
+ DTBMV(int, int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ DTBSV(int, int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ DTPMV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ DTPSV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ DTRMM(int, int, int, int, double, Allocation, Allocation): void  [API 23+, deprecated in 31]
+ DTRMV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ DTRSM(int, int, int, int, double, Allocation, Allocation): void  [API 23+, deprecated in 31]
+ DTRSV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ SGBMV(int, int, int, float, Allocation, Allocation, int, float, Allocation, int): void  [API 23+, deprecated in 31]
+ SGEMM(int, int, float, Allocation, Allocation, float, Allocation): void  [API 23+, deprecated in 31]
+ SGEMV(int, float, Allocation, Allocation, int, float, Allocation, int): void  [API 23+, deprecated in 31]
+ SGER(float, Allocation, int, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ SSBMV(int, int, float, Allocation, Allocation, int, float, Allocation, int): void  [API 23+, deprecated in 31]
+ SSPMV(int, float, Allocation, Allocation, int, float, Allocation, int): void  [API 23+, deprecated in 31]
+ SSPR(int, float, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ SSPR2(int, float, Allocation, int, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ SSYMM(int, int, float, Allocation, Allocation, float, Allocation): void  [API 23+, deprecated in 31]
+ SSYMV(int, float, Allocation, Allocation, int, float, Allocation, int): void  [API 23+, deprecated in 31]
+ SSYR(int, float, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ SSYR2(int, float, Allocation, int, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ SSYR2K(int, int, float, Allocation, Allocation, float, Allocation): void  [API 23+, deprecated in 31]
+ SSYRK(int, int, float, Allocation, float, Allocation): void  [API 23+, deprecated in 31]
+ STBMV(int, int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ STBSV(int, int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ STPMV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ STPSV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ STRMM(int, int, int, int, float, Allocation, Allocation): void  [API 23+, deprecated in 31]
+ STRMV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ STRSM(int, int, int, int, float, Allocation, Allocation): void  [API 23+, deprecated in 31]
+ STRSV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ ZGBMV(int, int, int, Double2, Allocation, Allocation, int, Double2, Allocation, int): void  [API 23+, deprecated in 31]
+ ZGEMM(int, int, Double2, Allocation, Allocation, Double2, Allocation): void  [API 23+, deprecated in 31]
+ ZGEMV(int, Double2, Allocation, Allocation, int, Double2, Allocation, int): void  [API 23+, deprecated in 31]
+ ZGERC(Double2, Allocation, int, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ ZGERU(Double2, Allocation, int, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ ZHBMV(int, int, Double2, Allocation, Allocation, int, Double2, Allocation, int): void  [API 23+, deprecated in 31]
+ ZHEMM(int, int, Double2, Allocation, Allocation, Double2, Allocation): void  [API 23+, deprecated in 31]
+ ZHEMV(int, Double2, Allocation, Allocation, int, Double2, Allocation, int): void  [API 23+, deprecated in 31]
+ ZHER(int, double, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ ZHER2(int, Double2, Allocation, int, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ ZHER2K(int, int, Double2, Allocation, Allocation, double, Allocation): void  [API 23+, deprecated in 31]
+ ZHERK(int, int, double, Allocation, double, Allocation): void  [API 23+, deprecated in 31]
+ ZHPMV(int, Double2, Allocation, Allocation, int, Double2, Allocation, int): void  [API 23+, deprecated in 31]
+ ZHPR(int, double, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ ZHPR2(int, Double2, Allocation, int, Allocation, int, Allocation): void  [API 23+, deprecated in 31]
+ ZSYMM(int, int, Double2, Allocation, Allocation, Double2, Allocation): void  [API 23+, deprecated in 31]
+ ZSYR2K(int, int, Double2, Allocation, Allocation, Double2, Allocation): void  [API 23+, deprecated in 31]
+ ZSYRK(int, int, Double2, Allocation, Double2, Allocation): void  [API 23+, deprecated in 31]
+ ZTBMV(int, int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ ZTBSV(int, int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ ZTPMV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ ZTPSV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ ZTRMM(int, int, int, int, Double2, Allocation, Allocation): void  [API 23+, deprecated in 31]
+ ZTRMV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ ZTRSM(int, int, int, int, Double2, Allocation, Allocation): void  [API 23+, deprecated in 31]
+ ZTRSV(int, int, int, Allocation, Allocation, int): void  [API 23+, deprecated in 31]
+ create(RenderScript): ScriptIntrinsicBLAS [static]  [API 23+, deprecated in 31]
```

## ScriptIntrinsicBlend — framework; API 17+, deprecated in 31 (44 +, 0 *, 2 ~, 0 -)

```
+ create(RenderScript, Element): ScriptIntrinsicBlend [static]  [API 17+, deprecated in 31]
+ forEachAdd(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEachAdd(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ forEachClear(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEachClear(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
~ forEachDst(Allocation, Allocation): void  [API 17+, deprecated in 31]
~ forEachDst(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ forEachDstAtop(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEachDstAtop(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ forEachDstIn(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEachDstIn(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ forEachDstOut(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEachDstOut(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ forEachDstOver(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEachDstOver(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ forEachMultiply(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEachMultiply(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ forEachSrc(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEachSrc(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ forEachSrcAtop(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEachSrcAtop(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ forEachSrcIn(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEachSrcIn(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ forEachSrcOut(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEachSrcOut(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ forEachSrcOver(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEachSrcOver(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ forEachSubtract(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEachSubtract(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ forEachXor(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEachXor(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ getKernelIDAdd(): Script.KernelID  [API 17+, deprecated in 31]
+ getKernelIDClear(): Script.KernelID  [API 17+, deprecated in 31]
+ getKernelIDDst(): Script.KernelID  [API 17+, deprecated in 31]
+ getKernelIDDstAtop(): Script.KernelID  [API 17+, deprecated in 31]
+ getKernelIDDstIn(): Script.KernelID  [API 17+, deprecated in 31]
+ getKernelIDDstOut(): Script.KernelID  [API 17+, deprecated in 31]
+ getKernelIDDstOver(): Script.KernelID  [API 17+, deprecated in 31]
+ getKernelIDMultiply(): Script.KernelID  [API 17+, deprecated in 31]
+ getKernelIDSrc(): Script.KernelID  [API 17+, deprecated in 31]
+ getKernelIDSrcAtop(): Script.KernelID  [API 17+, deprecated in 31]
+ getKernelIDSrcIn(): Script.KernelID  [API 17+, deprecated in 31]
+ getKernelIDSrcOut(): Script.KernelID  [API 17+, deprecated in 31]
+ getKernelIDSrcOver(): Script.KernelID  [API 17+, deprecated in 31]
+ getKernelIDSubtract(): Script.KernelID  [API 17+, deprecated in 31]
+ getKernelIDXor(): Script.KernelID  [API 17+, deprecated in 31]
```

## ScriptIntrinsicBlur — framework; API 17+, deprecated in 31 (7 +, 0 *, 0 ~, 0 -)

```
+ create(RenderScript, Element): ScriptIntrinsicBlur [static]  [API 17+, deprecated in 31]
+ forEach(Allocation): void  [API 17+, deprecated in 31]
+ forEach(Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ getFieldID_Input(): Script.FieldID  [API 17+, deprecated in 31]
+ getKernelID(): Script.KernelID  [API 17+, deprecated in 31]
+ setInput(Allocation): void  [API 17+, deprecated in 31]
+ setRadius(float): void  [API 17+, deprecated in 31]
```

## ScriptIntrinsicColorMatrix — framework; API 17+, deprecated in 31 (12 +, 0 *, 0 ~, 0 -)

```
+ create(RenderScript): ScriptIntrinsicColorMatrix [static]  [API 19+, deprecated in 31]
+ create(RenderScript, Element): ScriptIntrinsicColorMatrix [static]  [API 17+, deprecated in 19]
+ forEach(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEach(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ getKernelID(): Script.KernelID  [API 17+, deprecated in 31]
+ setAdd(Float4): void  [API 19+, deprecated in 31]
+ setAdd(float, float, float, float): void  [API 19+, deprecated in 31]
+ setColorMatrix(Matrix3f): void  [API 17+, deprecated in 31]
+ setColorMatrix(Matrix4f): void  [API 17+, deprecated in 31]
+ setGreyscale(): void  [API 17+, deprecated in 31]
+ setRGBtoYUV(): void  [API 17+, deprecated in 31]
+ setYUVtoRGB(): void  [API 17+, deprecated in 31]
```

## ScriptIntrinsicConvolve3x3 — framework; API 17+, deprecated in 31 (7 +, 0 *, 0 ~, 0 -)

```
+ create(RenderScript, Element): ScriptIntrinsicConvolve3x3 [static]  [API 17+, deprecated in 31]
+ forEach(Allocation): void  [API 17+, deprecated in 31]
+ forEach(Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ getFieldID_Input(): Script.FieldID  [API 17+, deprecated in 31]
+ getKernelID(): Script.KernelID  [API 17+, deprecated in 31]
+ setCoefficients(float[]): void  [API 17+, deprecated in 31]
+ setInput(Allocation): void  [API 17+, deprecated in 31]
```

## ScriptIntrinsicConvolve5x5 — framework; API 17+, deprecated in 31 (7 +, 0 *, 0 ~, 0 -)

```
+ create(RenderScript, Element): ScriptIntrinsicConvolve5x5 [static]  [API 17+, deprecated in 31]
+ forEach(Allocation): void  [API 17+, deprecated in 31]
+ forEach(Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ getFieldID_Input(): Script.FieldID  [API 17+, deprecated in 31]
+ getKernelID(): Script.KernelID  [API 17+, deprecated in 31]
+ setCoefficients(float[]): void  [API 17+, deprecated in 31]
+ setInput(Allocation): void  [API 17+, deprecated in 31]
```

## ScriptIntrinsicHistogram — framework; API 19+, deprecated in 31 (9 +, 0 *, 0 ~, 0 -)

```
+ create(RenderScript, Element): ScriptIntrinsicHistogram [static]  [API 19+, deprecated in 31]
+ forEach(Allocation): void  [API 19+, deprecated in 31]
+ forEach(Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ forEach_Dot(Allocation): void  [API 19+, deprecated in 31]
+ forEach_Dot(Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ getFieldID_Input(): Script.FieldID  [API 19+, deprecated in 31]
+ getKernelID_Separate(): Script.KernelID  [API 19+, deprecated in 31]
+ setDotCoefficients(float, float, float, float): void  [API 19+, deprecated in 31]
+ setOutput(Allocation): void  [API 19+, deprecated in 31]
```

## ScriptIntrinsicLUT — framework; API 17+, deprecated in 31 (9 +, 0 *, 0 ~, 0 -)

```
+ create(RenderScript, Element): ScriptIntrinsicLUT [static]  [API 17+, deprecated in 31]
+ destroy(): void  [API 17+]
+ forEach(Allocation, Allocation): void  [API 17+, deprecated in 31]
+ forEach(Allocation, Allocation, Script.LaunchOptions): void  [API 21+, deprecated in 31]
+ getKernelID(): Script.KernelID  [API 17+, deprecated in 31]
+ setAlpha(int, int): void  [API 17+, deprecated in 31]
+ setBlue(int, int): void  [API 17+, deprecated in 31]
+ setGreen(int, int): void  [API 17+, deprecated in 31]
+ setRed(int, int): void  [API 17+, deprecated in 31]
```

## ScriptIntrinsicResize — framework; API 20+, deprecated in 31 (6 +, 0 *, 0 ~, 0 -)

```
+ create(RenderScript): ScriptIntrinsicResize [static]  [API 20+, deprecated in 31]
+ forEach_bicubic(Allocation): void  [API 20+, deprecated in 31]
+ forEach_bicubic(Allocation, Script.LaunchOptions): void  [API 20+, deprecated in 31]
+ getFieldID_Input(): Script.FieldID  [API 20+, deprecated in 31]
+ getKernelID_bicubic(): Script.KernelID  [API 20+, deprecated in 31]
+ setInput(Allocation): void  [API 20+, deprecated in 31]
```

## ScriptIntrinsicYuvToRGB — framework; API 17+, deprecated in 31 (5 +, 0 *, 0 ~, 0 -)

```
+ create(RenderScript, Element): ScriptIntrinsicYuvToRGB [static]  [API 17+, deprecated in 31]
+ forEach(Allocation): void  [API 17+, deprecated in 31]
+ getFieldID_Input(): Script.FieldID  [API 17+, deprecated in 31]
+ getKernelID(): Script.KernelID  [API 17+, deprecated in 31]
+ setInput(Allocation): void  [API 17+, deprecated in 31]
```

## Short2 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Short2()  [API 11+, deprecated in 31]
+ Short2(short, short)  [API 14+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
```

## Short3 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Short3()  [API 11+, deprecated in 31]
+ Short3(short, short, short)  [API 14+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
+ z [field]  [API 11+, deprecated in 31]
```

## Short4 — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ Short4()  [API 11+, deprecated in 31]
+ Short4(short, short, short, short)  [API 14+, deprecated in 31]
+ w [field]  [API 11+, deprecated in 31]
+ x [field]  [API 11+, deprecated in 31]
+ y [field]  [API 11+, deprecated in 31]
+ z [field]  [API 11+, deprecated in 31]
```

## Type — framework; API 11+, deprecated in 31 (11 +, 0 *, 0 ~, 0 -)

```
+ createX(RenderScript, Element, int): Type [static]  [API 21+, deprecated in 31]
+ createXY(RenderScript, Element, int, int): Type [static]  [API 21+, deprecated in 31]
+ createXYZ(RenderScript, Element, int, int, int): Type [static]  [API 21+, deprecated in 31]
+ getCount(): int  [API 11+, deprecated in 31]
+ getElement(): Element  [API 11+, deprecated in 31]
+ getX(): int  [API 11+, deprecated in 31]
+ getY(): int  [API 11+, deprecated in 31]
+ getYuv(): int  [API 18+, deprecated in 31]
+ getZ(): int  [API 11+, deprecated in 31]
+ hasFaces(): boolean  [API 11+, deprecated in 31]
+ hasMipmaps(): boolean  [API 11+, deprecated in 31]
```

## Type.Builder — framework; API 11+, deprecated in 31 (8 +, 0 *, 0 ~, 0 -)

```
+ Builder(RenderScript, Element)  [API 11+, deprecated in 31]
+ create(): Type  [API 11+, deprecated in 31]
+ setFaces(boolean): Type.Builder  [API 11+, deprecated in 31]
+ setMipmaps(boolean): Type.Builder  [API 11+, deprecated in 31]
+ setX(int): Type.Builder  [API 11+, deprecated in 31]
+ setY(int): Type.Builder  [API 11+, deprecated in 31]
+ setYuvFormat(int): Type.Builder  [API 18+, deprecated in 31]
+ setZ(int): Type.Builder  [API 18+, deprecated in 31]
```

## Type.CubemapFace — framework; API 11+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ NEGATIVE_X [field]  [API 11+, deprecated in 31]
+ NEGATIVE_Y [field]  [API 11+, deprecated in 31]
+ NEGATIVE_Z [field]  [API 11+, deprecated in 31]
+ POSITIVE_X [field]  [API 14+, deprecated in 31]
+ POSITIVE_Y [field]  [API 14+, deprecated in 31]
+ POSITIVE_Z [field]  [API 14+, deprecated in 31]
+ POSITVE_X [field]  [API 11+, deprecated in 29]
+ POSITVE_Y [field]  [API 11+, deprecated in 29]
+ POSITVE_Z [field]  [API 11+, deprecated in 29]
+ valueOf(String): Type.CubemapFace [static]  [API 11+]
+ values(): Type.CubemapFace[] [static]  [API 11+]
```

