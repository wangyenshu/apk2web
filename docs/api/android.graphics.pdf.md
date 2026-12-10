# android.graphics.pdf

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## LoadParams — framework; API 35+ (1 +, 0 *, 0 ~, 0 -)

```
+ getPassword(): String  [API 35+]
```

## LoadParams.Builder — framework; API 35+ (3 +, 0 *, 0 ~, 0 -)

```
+ Builder()  [API 35+]
+ build(): LoadParams  [API 35+]
+ setPassword(String): LoadParams.Builder  [API 35+]
```

## PdfDocument — framework; API 19+ (7 +, 0 *, 0 ~, 0 -)

```
+ PdfDocument()  [API 19+]
+ close(): void  [API 19+]
+ finalize(): void  [API 19+]
+ finishPage(PdfDocument.Page): void  [API 19+]
+ getPages(): List  [API 19+]
+ startPage(PdfDocument.PageInfo): PdfDocument.Page  [API 19+]
+ writeTo(OutputStream): void  [API 19+]
```

## PdfDocument.Page — framework; API 19+ (2 +, 0 *, 0 ~, 0 -)

```
+ getCanvas(): Canvas  [API 19+]
+ getInfo(): PdfDocument.PageInfo  [API 19+]
```

## PdfDocument.PageInfo — framework; API 19+ (4 +, 0 *, 0 ~, 0 -)

```
+ getContentRect(): Rect  [API 19+]
+ getPageHeight(): int  [API 19+]
+ getPageNumber(): int  [API 19+]
+ getPageWidth(): int  [API 19+]
```

## PdfDocument.PageInfo.Builder — framework; API 19+ (3 +, 0 *, 0 ~, 0 -)

```
+ Builder(int, int, int)  [API 19+]
+ create(): PdfDocument.PageInfo  [API 19+]
+ setContentRect(Rect): PdfDocument.PageInfo.Builder  [API 19+]
```

## PdfRenderer — framework; API 21+ (10 +, 0 *, 0 ~, 0 -)

```
+ PdfRenderer(ParcelFileDescriptor)  [API 21+]
+ PdfRenderer(ParcelFileDescriptor, LoadParams)  [API 35+]
+ close(): void  [API 21+]
+ finalize(): void  [API 21+]
+ getDocumentLinearizationType(): int  [API 35+]
+ getPageCount(): int  [API 21+]
+ getPdfFormType(): int  [API 35+]
+ openPage(int): PdfRenderer.Page  [API 21+]
+ shouldScaleForPrinting(): boolean  [API 21+]
+ write(ParcelFileDescriptor, boolean): void  [API 35+]
```

## PdfRenderer.Page — framework; API 21+ (18 +, 0 *, 0 ~, 0 -)

```
+ applyEdit(FormEditRecord): List  [API 35+]
+ close(): void  [API 21+]
+ finalize(): void  [API 21+]
+ getFormWidgetInfoAtIndex(int): FormWidgetInfo  [API 35+]
+ getFormWidgetInfoAtPosition(int, int): FormWidgetInfo  [API 35+]
+ getFormWidgetInfos(): List  [API 35+]
+ getFormWidgetInfos(int[]): List  [API 35+]
+ getGotoLinks(): List  [API 35+]
+ getHeight(): int  [API 21+]
+ getImageContents(): List  [API 35+]
+ getIndex(): int  [API 21+]
+ getLinkContents(): List  [API 35+]
+ getTextContents(): List  [API 35+]
+ getWidth(): int  [API 21+]
+ render(Bitmap, Rect, Matrix, RenderParams): void  [API 35+]
+ render(Bitmap, Rect, Matrix, int): void  [API 21+]
+ searchText(String): List  [API 35+]
+ selectContent(SelectionBoundary, SelectionBoundary): PageSelection  [API 35+]
```

## PdfRendererPreV — framework; API 35+ (9 +, 0 *, 0 ~, 0 -)

```
+ PdfRendererPreV(ParcelFileDescriptor)  [API 35+]
+ PdfRendererPreV(ParcelFileDescriptor, LoadParams)  [API 35+]
+ close(): void  [API 35+]
+ finalize(): void  [API 35+]
+ getDocumentLinearizationType(): int  [API 35+]
+ getPageCount(): int  [API 35+]
+ getPdfFormType(): int  [API 35+]
+ openPage(int): PdfRendererPreV.Page  [API 35+]
+ write(ParcelFileDescriptor, boolean): void  [API 35+]
```

## PdfRendererPreV.Page — framework; API 35+ (17 +, 0 *, 0 ~, 0 -)

```
+ applyEdit(FormEditRecord): List  [API 35+]
+ close(): void  [API 35+]
+ finalize(): void  [API 35+]
+ getFormWidgetInfoAtIndex(int): FormWidgetInfo  [API 35+]
+ getFormWidgetInfoAtPosition(int, int): FormWidgetInfo  [API 35+]
+ getFormWidgetInfos(): List  [API 35+]
+ getFormWidgetInfos(int[]): List  [API 35+]
+ getGotoLinks(): List  [API 35+]
+ getHeight(): int  [API 35+]
+ getImageContents(): List  [API 35+]
+ getIndex(): int  [API 35+]
+ getLinkContents(): List  [API 35+]
+ getTextContents(): List  [API 35+]
+ getWidth(): int  [API 35+]
+ render(Bitmap, Rect, Matrix, RenderParams): void  [API 35+]
+ searchText(String): List  [API 35+]
+ selectContent(SelectionBoundary, SelectionBoundary): PageSelection  [API 35+]
```

## RenderParams — framework; API 35+ (2 +, 0 *, 0 ~, 0 -)

```
+ getRenderFlags(): int  [API 35+]
+ getRenderMode(): int  [API 35+]
```

## RenderParams.Builder — framework; API 35+ (4 +, 0 *, 0 ~, 0 -)

```
+ Builder(int)  [API 35+]
+ build(): RenderParams  [API 35+]
+ setRenderFlags(int): RenderParams.Builder  [API 35+]
+ setRenderFlags(int, int): RenderParams.Builder  [API 35+]
```

