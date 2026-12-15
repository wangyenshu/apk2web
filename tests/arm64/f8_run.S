// The AArch64 random-instruction test's runner: fz_run(state, block) loads every general-purpose, vector and flag
// register from the state block, makes SP point at it, jumps to the block (which reloads x16, runs one instruction
// and branches to fz_after) and saves the registers back. State layout (8-byte words): x0-x30, NZCV, q0-q31 (64 words),
// FPSR, the caller's SP, the block address, FPCR.
	.text
	.globl fz_run
	.type fz_run, %function
fz_run:
	stp x29, x30, [sp, #-160]!
	stp x19, x20, [sp, #16]
	stp x21, x22, [sp, #32]
	stp x23, x24, [sp, #48]
	stp x25, x26, [sp, #64]
	stp x27, x28, [sp, #80]
	stp d8, d9, [sp, #96]
	stp d10, d11, [sp, #112]
	stp d12, d13, [sp, #128]
	stp d14, d15, [sp, #144]
	mov x2, sp
	mov sp, x0
	str x2, [sp, #776]
	str x1, [sp, #784]
	ldr x2, [sp, #792]
	msr fpcr, x2
	ldr x2, [sp, #768]
	msr fpsr, x2
	ldr x2, [sp, #248]
	msr nzcv, x2
	ldp q0, q1, [sp, #256]
	ldp q2, q3, [sp, #288]
	ldp q4, q5, [sp, #320]
	ldp q6, q7, [sp, #352]
	ldp q8, q9, [sp, #384]
	ldp q10, q11, [sp, #416]
	ldp q12, q13, [sp, #448]
	ldp q14, q15, [sp, #480]
	ldp q16, q17, [sp, #512]
	ldp q18, q19, [sp, #544]
	ldp q20, q21, [sp, #576]
	ldp q22, q23, [sp, #608]
	ldp q24, q25, [sp, #640]
	ldp q26, q27, [sp, #672]
	ldp q28, q29, [sp, #704]
	ldp q30, q31, [sp, #736]
	ldp x0, x1, [sp, #0]
	ldp x2, x3, [sp, #16]
	ldp x4, x5, [sp, #32]
	ldp x6, x7, [sp, #48]
	ldp x8, x9, [sp, #64]
	ldp x10, x11, [sp, #80]
	ldp x12, x13, [sp, #96]
	ldp x14, x15, [sp, #112]
	ldr x17, [sp, #136]
	ldp x18, x19, [sp, #144]
	ldp x20, x21, [sp, #160]
	ldp x22, x23, [sp, #176]
	ldp x24, x25, [sp, #192]
	ldp x26, x27, [sp, #208]
	ldp x28, x29, [sp, #224]
	ldr x30, [sp, #240]
	ldr x16, [sp, #784]
	br x16
	.globl fz_after
	.hidden fz_after   // (a direct branch: no PLT stub, which would change x16 and x17)
fz_after:
	stp x0, x1, [sp, #0]
	stp x2, x3, [sp, #16]
	stp x4, x5, [sp, #32]
	stp x6, x7, [sp, #48]
	stp x8, x9, [sp, #64]
	stp x10, x11, [sp, #80]
	stp x12, x13, [sp, #96]
	stp x14, x15, [sp, #112]
	stp x16, x17, [sp, #128]
	stp x18, x19, [sp, #144]
	stp x20, x21, [sp, #160]
	stp x22, x23, [sp, #176]
	stp x24, x25, [sp, #192]
	stp x26, x27, [sp, #208]
	stp x28, x29, [sp, #224]
	str x30, [sp, #240]
	mrs x0, nzcv
	str x0, [sp, #248]
	mrs x0, fpsr
	str x0, [sp, #768]
	stp q0, q1, [sp, #256]
	stp q2, q3, [sp, #288]
	stp q4, q5, [sp, #320]
	stp q6, q7, [sp, #352]
	stp q8, q9, [sp, #384]
	stp q10, q11, [sp, #416]
	stp q12, q13, [sp, #448]
	stp q14, q15, [sp, #480]
	stp q16, q17, [sp, #512]
	stp q18, q19, [sp, #544]
	stp q20, q21, [sp, #576]
	stp q22, q23, [sp, #608]
	stp q24, q25, [sp, #640]
	stp q26, q27, [sp, #672]
	stp q28, q29, [sp, #704]
	stp q30, q31, [sp, #736]
	ldr x0, [sp, #776]
	mov sp, x0
	msr fpcr, xzr
	msr fpsr, xzr
	ldp d14, d15, [sp, #144]
	ldp d12, d13, [sp, #128]
	ldp d10, d11, [sp, #112]
	ldp d8, d9, [sp, #96]
	ldp x27, x28, [sp, #80]
	ldp x25, x26, [sp, #64]
	ldp x23, x24, [sp, #48]
	ldp x21, x22, [sp, #32]
	ldp x19, x20, [sp, #16]
	ldp x29, x30, [sp], #160
	ret
	.size fz_run, . - fz_run
