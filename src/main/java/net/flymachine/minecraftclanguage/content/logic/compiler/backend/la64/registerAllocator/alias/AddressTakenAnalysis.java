package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.alias;

import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.LoadAddress;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Pseudo;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.ProcedureContext;

import java.util.BitSet;

public final class AddressTakenAnalysis {

    private AddressTakenAnalysis() {
    }

    public static BitSet analyze(ProcedureContext ctx) {
        return new AddressTakenAnalysis().run(ctx);
    }

    private BitSet run(ProcedureContext ctx) {
        BitSet aliasedPseudo = new BitSet();
        for (var block : ctx.cfg().blocks()) {
            for (var inst : block.instructions()) {
                if (inst instanceof LoadAddress loadAddress) {
                    if (loadAddress.obj instanceof Pseudo pseudo) {
                        aliasedPseudo.set(ctx.interner().intern(pseudo));
                    }
                }
            }
        }
        return aliasedPseudo;
    }
}
