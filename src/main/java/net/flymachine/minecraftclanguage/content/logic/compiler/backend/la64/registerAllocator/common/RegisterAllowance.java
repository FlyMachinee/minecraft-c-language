package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common;

import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.FloatingPointRegister;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.GeneralPurposeRegister;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.LA64Register;


import java.util.EnumSet;

import static net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.FloatingPointRegister.*;
import static net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.GeneralPurposeRegister.*;

public final class RegisterAllowance {

    private RegisterAllowance(boolean isGpr, EnumSet<? extends LA64Register> staticReg,
        EnumSet<? extends LA64Register> argumentReg,
        EnumSet<? extends LA64Register> temporaryReg) {
        this.isGpr = isGpr;
        this.staticReg = staticReg;
        this.argumentReg = argumentReg;
        this.temporaryReg = temporaryReg;
    }

    public static final EnumSet<GeneralPurposeRegister> STATIC_GPR = EnumSet.range(S0, S8);
    public static final EnumSet<GeneralPurposeRegister> ARGUMENT_GPR = EnumSet.range(A0, A7);
    public static final EnumSet<GeneralPurposeRegister> TEMPORARY_GPR = EnumSet.range(T4, T8);

    public static final EnumSet<FloatingPointRegister> STATIC_FPR = EnumSet.range(FS0, FS7);
    public static final EnumSet<FloatingPointRegister> ARGUMENT_FPR = EnumSet.range(FA0, FA7);
    public static final EnumSet<FloatingPointRegister> TEMPORARY_FPR = EnumSet.range(FT2, FT15);

    public final boolean isGpr;
    public final EnumSet<? extends LA64Register> staticReg;
    public final EnumSet<? extends LA64Register> argumentReg;
    public final EnumSet<? extends LA64Register> temporaryReg;

    public static final RegisterAllowance GPR_ALLOWANCE =
        new RegisterAllowance(true, STATIC_GPR, ARGUMENT_GPR, TEMPORARY_GPR);
    public static final RegisterAllowance FPR_ALLOWANCE =
        new RegisterAllowance(false, STATIC_FPR, ARGUMENT_FPR, TEMPORARY_FPR);
}
