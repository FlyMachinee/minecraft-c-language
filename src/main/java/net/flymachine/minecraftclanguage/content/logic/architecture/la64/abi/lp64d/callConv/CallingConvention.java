package net.flymachine.minecraftclanguage.content.logic.architecture.la64.abi.lp64d.callConv;

import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.FloatingPointRegister;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.GeneralPurposeRegister;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.AsmType;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.type.*;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.type.record.Field;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.FloatingPointRegister.*;
import static net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.GeneralPurposeRegister.*;

public final class CallingConvention {

    public static final GeneralPurposeRegister[] GAR_REGS = {A0, A1, A2, A3, A4, A5, A6, A7};
    public static final FloatingPointRegister[] FAR_REGS = {FA0, FA1, FA2, FA3, FA4, FA5, FA6, FA7};
    public static final int MAX_GAR = GAR_REGS.length;
    public static final int MAX_FAR = FAR_REGS.length;
    public static final int GRLEN = 8;

    private CallingConvention() { }

    /**
     * 根据调用约定，分配函数参数和返回值的寄存器/栈位置
     *
     * @param funcType 函数类型
     */
    public static Signature allocate(FunctionType funcType) {
        return allocate(funcType.returnType(), funcType.parameterTypes());
    }

    /**
     * 分配被调用端的具名形参。对象副本由调用者分配，入参栈偏移只包含传参槽
     */
    public static CalleeLayout allocateCallee(FunctionType funcType) {
        State state = new State(true);
        Signature signature = allocate(funcType.returnType(), funcType.parameterTypes(),
                                       funcType.parameterCount(), state);
        VariadicArea variadicArea = funcType.isVariadic() ? new VariadicArea(state.garUsed, state.stackOffset) : null;
        return new CalleeLayout(signature, variadicArea);
    }

    /**
     * 根据调用实参，分配每个实参和返回值的寄存器/栈位置
     */
    public static Signature allocateCaller(FunctionType funcType, List<Type> argumentTypes) {
        int fixedCount = funcType.parameterCount();
        if (argumentTypes.size() < fixedCount || !funcType.isVariadic() && argumentTypes.size() != fixedCount) {
            throw new IllegalArgumentException("Argument count does not match function type: " + funcType);
        }
        if (!funcType.isVariadic()) {
            return allocate(funcType);
        }

        List<Type> paramTypes = new ArrayList<>(argumentTypes.size());
        paramTypes.addAll(funcType.parameterTypes().subList(0, fixedCount));
        paramTypes.addAll(argumentTypes.subList(fixedCount, argumentTypes.size()));
        return allocate(funcType.returnType(), paramTypes, fixedCount, new State());
    }

    /**
     * 根据调用约定，分配函数返回值的寄存器/栈位置
     *
     * @param returnType 返回类型
     */
    public static Placement allocateReturn(Type returnType) {
        return allocateReturn(returnType, new State());
    }

    /**
     * 根据调用约定，分配函数参数和返回值的寄存器/栈位置
     *
     * @param returnType 返回类型
     * @param paramTypes 参数类型列表
     */
    public static Signature allocate(@NotNull Type returnType, @NotNull List<Type> paramTypes) {
        return allocate(returnType, paramTypes, paramTypes.size(), new State());
    }

    private static Signature allocate(Type returnType, List<Type> paramTypes, int fixedCount, State s) {
        // 先处理返回值：大结构体返回会占用 a0 作为隐藏指针
        Placement ret = allocateReturn(returnType, s);

        // (void) 函数没有参数，直接返回
        if (paramTypes.isEmpty() || paramTypes.size() == 1 && paramTypes.get(0).isVoid()) {
            return new Signature(List.of(), ret, s.stackOffset);
        }

        List<Placement> params = new ArrayList<>(paramTypes.size());
        List<Integer> byRefIndices = new ArrayList<>();
        for (int i = 0; i < paramTypes.size(); i++) {
            Type type = paramTypes.get(i);
            Placement p = i < fixedCount ? allocateParam(type, s) : allocateVariadicParam(type, s);
            if (!s.callee && p instanceof Placement.ByReference) {
                byRefIndices.add(i);
            }
            params.add(p);
        }

        // 先排完所有栈上传递的参数槽，再分配按引用传递的对象副本，这个空间由调用者分配
        for (int idx : byRefIndices) {
            Placement.ByReference br = (Placement.ByReference) params.get(idx);
            Type t = paramTypes.get(idx);
            Slot.Stack copySlot = allocStackAligned(s, t.sizeof(), t.alignof());
            params.set(idx, new Placement.ByReference(br.pointerSlot(), copySlot));
        }

        return new Signature(List.copyOf(params), ret, s.stackOffset);
    }

    private record FlatInfo(int floatCount, int intCount, boolean isFirstFloat) {
        boolean onlyFloat() {
            return intCount == 0 && floatCount > 0;
        }
    }

    private static @Nullable FlatInfo flatten(Type type) {
        type = type.unwrap();
        if (type.isDouble()) {
            return new FlatInfo(1, 0, true);
        }
        if (type.isInteger() || type.isPointer()) {
            return new FlatInfo(0, 1, false);
        }
        if (type instanceof ArrayType at) {
            int n = (int) at.size().value();
            FlatInfo elem = flatten(at.elementType());
            if (elem == null) {
                return null;
            }
            return new FlatInfo(elem.floatCount() * n, elem.intCount() * n, elem.isFirstFloat());
        }
        if (type instanceof StructType st) {
            int f = 0, i = 0;
            boolean firstFloat = false;
            List<Field> fields = st.fields();
            for (int idx = 0; idx < fields.size(); idx++) {
                FlatInfo fi = flatten(fields.get(idx).type);
                if (fi == null) {
                    return null;
                }
                if (idx == 0) {
                    firstFloat = fi.isFirstFloat();
                }
                f += fi.floatCount();
                i += fi.intCount();
            }
            return new FlatInfo(f, i, firstFloat);
        }
        if (type.isUnion()) {
            // 含联合体成员的聚合体整体走默认路径，与 gcc 和 clang 看齐
            return null;
        }
        throw new IllegalArgumentException("Unsupported type for flatten: " + type);
    }

    private static Placement allocateParam(Type t, State s) {
        t = t.unwrap();
        if (t.isScalar()) {
            return allocateScalar(t.toAsmType(), s);
        }
        if (t instanceof StructType st) {
            return allocateStruct(st, s);
        }
        if (t instanceof UnionType ut) {
            return allocateUnion(ut, s);
        }
        throw new IllegalArgumentException("Unsupported parameter type: " + t);
    }

    public record VariadicArgumentLayout(long payloadSize, boolean indirect) {
        public long slotSize() {
            return (payloadSize + GRLEN - 1) & -GRLEN;
        }
    }

    public static VariadicArgumentLayout variadicArgumentLayout(Type type) {
        type = type.unwrap();
        if (!type.isScalar() && !type.isRecord()) {
            throw new IllegalArgumentException("Unsupported variadic argument type: " + type);
        }

        long size = type.sizeof();
        if (size == 0) {
            throw new IllegalArgumentException("Empty variadic aggregate is not supported");
        }
        boolean indirect = size > 2 * GRLEN;
        return new VariadicArgumentLayout(indirect ? GRLEN : size, indirect);
    }

    private static Placement allocateVariadicParam(Type type, State s) {
        var layout = variadicArgumentLayout(type);
        if (layout.indirect()) {
            return allocateByReference(s);
        }
        if (type.isScalar()) {
            return allocateSingleGar(type.toAsmType(), s);
        }

        int size = (int) layout.payloadSize();
        if (size <= GRLEN) {
            return allocateSingleGar(slotAsmType(size), s);
        }
        return allocateGarPair(s, GRLEN, size - GRLEN);
    }

    private static Placement allocateScalar(AsmType t, State s) {
        return t.equals(AsmType.DOUBLE) ? allocateSingleFar(s) : allocateSingleGar(t, s);
    }

    private static Placement allocateStruct(StructType st, State s) {
        int size = (int) st.sizeof();
        if (size == 0) {
            throw new IllegalArgumentException("Empty struct is not supported");
        }
        if (size > 2 * GRLEN) {
            return allocateByReference(s);
        }

        FlatInfo fi = flatten(st);
        if (fi != null) {
            if (fi.onlyFloat()) {
                return size <= GRLEN ? allocateSingleFar(s) : allocateFarPair(s);
            }
            if (size > GRLEN && fi.floatCount() == 1 && fi.intCount() == 1) {
                return allocateMixedFarGar(fi, s);
            }
        }
        if (size <= GRLEN) {
            return allocateSingleGar(slotAsmType(size), s);
        }
        return allocateGarPair(s, GRLEN, size - GRLEN);
    }

    private static Placement allocateUnion(UnionType ut, State s) {
        int size = (int) ut.sizeof();
        if (size == 0) {
            throw new IllegalArgumentException("Empty union is not supported");
        }
        if (size > 2 * GRLEN) {
            return allocateByReference(s);
        }
        if (size <= GRLEN) {
            return allocateSingleGar(slotAsmType(size), s);
        }
        // GRLEN < size <= 2 * GRLEN
        return allocateGarPair(s, GRLEN, size - GRLEN);
    }

    private static Placement allocateSingleGar(AsmType t, State s) {
        if (s.garUsed < MAX_GAR) {
            return one(new Slot.GAR(s.garUsed++, t));
        }
        return one(allocStack(s, t));
    }

    private static Placement allocateSingleFar(State s) {
        if (s.farUsed < MAX_FAR) {
            return one(new Slot.FAR(s.farUsed++, AsmType.DOUBLE));
        }
        return allocateSingleGar(AsmType.DOUBLE, s);
    }

    private static Placement allocateGarPair(State s, int w0, int w1) {
        AsmType t0 = slotAsmType(w0);
        AsmType t1 = slotAsmType(w1);
        int remaining = MAX_GAR - s.garUsed;

        if (remaining >= 2) {
            return slots(new Slot.GAR(s.garUsed++, t0), new Slot.GAR(s.garUsed++, t1));
        }
        if (remaining == 1) {
            return slots(new Slot.GAR(s.garUsed++, t0), allocStack(s, t1));
        }
        return slots(allocStack(s, t0), allocStack(s, t1));
    }

    private static Placement allocateFarPair(State s) {
        if (s.farUsed + 2 <= MAX_FAR) {
            return slots(new Slot.FAR(s.farUsed++, AsmType.DOUBLE),
                         new Slot.FAR(s.farUsed++, AsmType.DOUBLE));
        }
        return allocateGarPair(s, GRLEN, GRLEN);
    }

    private static Placement allocateMixedFarGar(FlatInfo fi, State s) {
        if (s.farUsed < MAX_FAR && s.garUsed < MAX_GAR) {
            if (fi.isFirstFloat) {
                return slots(new Slot.FAR(s.farUsed++, AsmType.DOUBLE),
                             new Slot.GAR(s.garUsed++, AsmType.DWORD));
            }
            return slots(new Slot.GAR(s.garUsed++, AsmType.DWORD),
                         new Slot.FAR(s.farUsed++, AsmType.DOUBLE));
        }
        return allocateGarPair(s, GRLEN, GRLEN);
    }

    private static Placement allocateByReference(State s) {
        Slot pointerSlot;
        if (s.garUsed < MAX_GAR) {
            pointerSlot = new Slot.GAR(s.garUsed++, AsmType.DWORD);
        } else {
            pointerSlot = allocStack(s, AsmType.DWORD);
        }
        return new Placement.ByReference(pointerSlot, null);
    }

    private static Placement allocateReturn(Type type, State s) {
        if (type.isVoid()) {
            return new Placement.Ignored();
        }

        // 返回值的传递方式与第一个同类型命名参数的传递方式相同
        Placement ret = allocateParam(type, new State());
        if (ret instanceof Placement.ByReference) {
            // 如果这样的实参是通过引用传递的，则调用者为返回值分配内存，并将地址作为隐式的第一个参数传递
            s.garUsed++;
        }
        return ret;
    }

    private static Placement one(Slot s) {
        return new Placement.InSlots(List.of(s));
    }

    private static Placement slots(Slot... ss) {
        return new Placement.InSlots(List.of(ss));
    }

    private static Slot allocStack(State s, AsmType t) {
        long off = s.stackOffset;
        long roundedSize = (t.size() + GRLEN - 1) & -GRLEN;
        s.stackOffset = off + roundedSize;
        return new Slot.Stack(off, t);
    }

    private static Slot.Stack allocStackAligned(State s, long size, long alignment) {
        long off = s.stackOffset;
        off = (off + alignment - 1) / alignment * alignment;
        s.stackOffset = off + size;
        return new Slot.Stack(off, new AsmType.ByteArray(size, alignment));
    }

    private static AsmType slotAsmType(int bytes) {
        return switch (bytes) {
            case 1 -> AsmType.BYTE;
            case 2 -> AsmType.HALF;
            case 4 -> AsmType.WORD;
            case 8 -> AsmType.DWORD;
            default -> new AsmType.ByteArray(bytes, GRLEN);
        };
    }

    private static final class State {
        final boolean callee;
        int garUsed = 0;
        int farUsed = 0;
        long stackOffset = 0;

        State() {
            this(false);
        }

        State(boolean callee) {
            this.callee = callee;
        }
    }

    /**
     * 被调用函数的入口布局，包含返回值约定和具名形参的位置
     *
     * @param signature    返回值和具名形参的布局。栈大小只计入入参槽，不包含调用者为间接传递分配的对象副本
     * @param variadicArea 变参区域布局，定参函数为 null
     */
    public record CalleeLayout(Signature signature, @Nullable VariadicArea variadicArea) { }

    /**
     * 变参函数的入口布局
     * <p>
     * 所有偏移都相对于函数入口时的 $sp，即建立栈帧后的 $fp
     *
     * @param firstGar        分配完固定形参（含隐藏返回指针）后，第一个可能承载可变实参的 GAR，等于 MAX_GAR 表示没有剩余 GAR
     * @param nextStackOffset 固定形参分配后，下一个可用入参栈槽的偏移
     */
    public record VariadicArea(int firstGar, long nextStackOffset) {

        /**
         * 返回指定 GAR 的保存槽偏移。每槽占 GRLEN 字节
         * <p>
         * a7 的保存槽位于 FP - 8，紧邻 FP + 0 处的第一个入参栈槽
         */
        public long garOffset(int index) {
            return (long) (index - MAX_GAR) * GRLEN;
        }

        /**
         * 返回 va_start 使用的起始偏移
         * <p>
         * 有剩余 GAR 时从第一个保存槽开始，否则从具名栈参数之后开始
         */
        public long firstVarArgOffset() {
            return firstGar == MAX_GAR ? nextStackOffset : garOffset(firstGar);
        }

        /**
         * 返回变参函数寄存器保存区的字节大小
         * <p>
         * 填充位于低地址侧（栈底），各 GAR 的保存槽偏移保持固定
         */
        public long saveSize() {
            return -garOffset(firstGar);
        }
    }
}

