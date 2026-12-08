package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common;

import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.FloatingPointRegister;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.GeneralPurposeRegister;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.LA64Register;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Pseudo;

import java.util.*;

public final class OperandInterner {

    public enum Kind {PSEUDO, PHYSICAL}

    private final Map<Object, Integer> operandToIdxMap = new HashMap<>();
    private final List<Object> idxToOperandList = new ArrayList<>();

    public int intern(Pseudo pseudo) {
        return internObject(pseudo);
    }

    public int intern(GeneralPurposeRegister gpr) {
        return internObject(gpr);
    }

    public int intern(FloatingPointRegister fpr) {
        return internObject(fpr);
    }

    public int intern(HighLevelOperand operand) {
        if (operand instanceof Pseudo) {
            return intern((Pseudo) operand);
        } else if (operand instanceof GeneralPurposeRegister) {
            return intern((GeneralPurposeRegister) operand);
        } else if (operand instanceof FloatingPointRegister) {
            return intern((FloatingPointRegister) operand);
        } else {
            throw new IllegalArgumentException("Unsupported operand type: " + operand.getClass().getName());
        }
    }

    private int internObject(Object operand) {
        Objects.requireNonNull(operand, "operand cannot be null");
        return operandToIdxMap.computeIfAbsent(operand, op -> {
            int index = idxToOperandList.size();
            idxToOperandList.add(op);
            return index;
        });
    }

    public boolean contains(HighLevelOperand operand) {
        return operandToIdxMap.containsKey(operand);
    }

    public int indexOf(HighLevelOperand operand) {
        return operandToIdxMap.get(operand);
    }

    public HighLevelOperand operandAt(int index) {
        return (HighLevelOperand) idxToOperandList.get(index);
    }

    public Pseudo pseudoAt(int index) {
        return (Pseudo) idxToOperandList.get(index);
    }

    public GeneralPurposeRegister gprAt(int index) {
        return (GeneralPurposeRegister) idxToOperandList.get(index);
    }

    public FloatingPointRegister fprAt(int index) {
        return (FloatingPointRegister) idxToOperandList.get(index);
    }

    public LA64Register registerAt(int index) {
        return (LA64Register) idxToOperandList.get(index);
    }

    public Kind kindOf(int index) {
        Object operand = idxToOperandList.get(index);
        if (operand instanceof Pseudo) {
            return Kind.PSEUDO;
        } else if (operand instanceof GeneralPurposeRegister || operand instanceof FloatingPointRegister) {
            return Kind.PHYSICAL;
        } else {
            throw new IllegalArgumentException("Unsupported operand type: " + operand.getClass().getName());
        }
    }

    public boolean isPseudo(int index) {
        return kindOf(index) == Kind.PSEUDO;
    }

    public boolean isPhysical(int index) {
        return kindOf(index) == Kind.PHYSICAL;
    }

    public int size() {
        return idxToOperandList.size();
    }
}
