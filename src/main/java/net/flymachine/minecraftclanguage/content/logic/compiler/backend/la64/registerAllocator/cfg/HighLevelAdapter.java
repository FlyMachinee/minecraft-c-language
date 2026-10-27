package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.cfg;

import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.*;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.ControlFlowGraphAdapter;

import java.util.Optional;

public final class HighLevelAdapter implements ControlFlowGraphAdapter<HighLevelInstruction> {

    public static final HighLevelAdapter INSTANCE = new HighLevelAdapter();

    private HighLevelAdapter() { }

    @Override
    public Optional<String> labelOf(HighLevelInstruction inst) {
        return inst instanceof Label label ? Optional.of(label.name) : Optional.empty();
    }

    @Override
    public Optional<String> targetOf(HighLevelInstruction inst) {
        if (inst instanceof Branch branch) {
            return Optional.of(branch.target);
        } else if (inst instanceof BranchIfZero branchIfZero) {
            return Optional.of(branchIfZero.target);
        } else if (inst instanceof BranchIfNotZero branchIfNotZero) {
            return Optional.of(branchIfNotZero.target);
        } else if (inst instanceof BranchIfComparison branchIfComparison) {
            return Optional.of(branchIfComparison.target);
        } else if (inst instanceof BranchIfCCZero branchIfCCZero) {
            return Optional.of(branchIfCCZero.target);
        } else if (inst instanceof BranchIfCCNotZero branchIfCCNotZero) {
            return Optional.of(branchIfCCNotZero.target);
        } else {
            return Optional.empty();
        }
    }

    @Override
    public boolean isLabel(HighLevelInstruction inst) {
        return inst instanceof Label;
    }

    @Override
    public boolean isUnconditionalJump(HighLevelInstruction inst) {
        return inst instanceof Branch;
    }

    @Override
    public boolean isConditionalJump(HighLevelInstruction inst) {
        return inst instanceof BranchIfZero ||
               inst instanceof BranchIfNotZero ||
               inst instanceof BranchIfComparison ||
               inst instanceof BranchIfCCZero ||
               inst instanceof BranchIfCCNotZero;
    }

    @Override
    public boolean isReturn(HighLevelInstruction inst) {
        return inst instanceof Ret;
    }

    @Override
    public HighLevelInstruction makeLabel(String label) {
        return new Label(label);
    }
}
