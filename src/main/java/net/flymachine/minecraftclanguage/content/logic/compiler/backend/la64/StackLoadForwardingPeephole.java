package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64;

import net.flymachine.minecraftclanguage.content.logic.assembler.la64.assembly.LA64AsmInstruction;
import net.flymachine.minecraftclanguage.content.logic.assembler.la64.assembly.LA64AsmStatement;

import java.util.ArrayList;
import java.util.List;

import static net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.GeneralPurposeRegister.FP;
import static net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.GeneralPurposeRegister.SP;

public final class StackLoadForwardingPeephole {

    private StackLoadForwardingPeephole() { }

    static List<LA64AsmStatement> run(List<LA64AsmStatement> assembly) {
        List<LA64AsmStatement> result = new ArrayList<>(assembly.size());

        // st.w $t0, $fp, imm
        // ld.w $t1, $fp, imm
        // =>
        // st.w $t0, $fp, imm
        // move $t1, $t0

        for (int i = 0; i < assembly.size(); i++) {
            LA64AsmStatement statement = assembly.get(i);
            result.add(statement);

            if (statement instanceof LA64AsmInstruction store && store.mnemonic().equals("st.d")
                && i + 1 < assembly.size() && assembly.get(i + 1) instanceof LA64AsmInstruction load
                && load.mnemonic().equals("ld.d") && sameStackSlot(store, load)) {
                var src = store.getOperand(0);
                var dst = load.getOperand(0);
                if (!src.equals(dst)) {
                    result.add(new LA64AsmInstruction("move", List.of(dst, src)));
                }
                i++;
            }

            if (statement instanceof LA64AsmInstruction store && store.mnemonic().equals("st.w")
                && i + 1 < assembly.size() && assembly.get(i + 1) instanceof LA64AsmInstruction load
                && load.mnemonic().equals("ld.w") && sameStackSlot(store, load)) {
                var src = store.getOperand(0);
                var dst = load.getOperand(0);
                if (!src.equals(dst)) {
                    result.add(new LA64AsmInstruction("move", List.of(dst, src)));
                }
                i++;
            }
        }

        return result;
    }

    private static boolean sameStackSlot(LA64AsmInstruction store, LA64AsmInstruction load) {
        var rj = store.getOperand(1);
        var si12 = store.getOperand(2);
        return (rj == FP || rj == SP) && rj == load.getOperand(1) && si12.equals(load.getOperand(2));
    }
}
