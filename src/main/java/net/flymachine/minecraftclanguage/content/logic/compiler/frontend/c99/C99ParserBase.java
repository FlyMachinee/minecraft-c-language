package net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99;

import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.antlr.C99Lexer;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.antlr.C99Parser;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.helper.scope.ScopeStack;
import org.antlr.v4.runtime.Parser;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.TokenStream;
import org.antlr.v4.runtime.tree.TerminalNode;

import java.util.Map;

public abstract class C99ParserBase extends Parser {

    protected enum NameKind {TYPEDEF, ORDINARY}

    private final ScopeStack<String, NameKind> names = new ScopeStack<>();

    protected C99ParserBase(TokenStream input) {
        super(input);
    }

    protected boolean isTypedefName() {
        return isTypedefName(1);
    }

    private boolean isTypedefName(int k) {
        Token token = _input.LT(k);
        return token.getType() == C99Lexer.Identifier
               && names.declarationOf(token.getText()).orElse(null) == NameKind.TYPEDEF;
    }

    protected boolean isTypeName() {
        // | {!isTypeName()}? Sizeof unaryExpression
        // | {isTypeName()}? Sizeof LeftParen typeName RightParen
        int paren = _input.LA(1) == C99Lexer.Sizeof ? 2 : 1;
        return _input.LA(paren) == C99Lexer.LeftParen && startsTypeName(paren + 1);
    }

    protected boolean startsParameterTypeList() {
        // | { startsParameterTypeList() }? LeftParen parameterTypeList RightParen
        int next = _input.LA(2);
        return next == C99Lexer.Extern || next == C99Lexer.Static || next == C99Lexer.Typedef
               || startsTypeName(2);
    }

    private boolean startsTypeName(int k) {
        return switch (_input.LA(k)) {
            case C99Lexer.Void, C99Lexer.Char, C99Lexer.Int, C99Lexer.Long, C99Lexer.Double,
                 C99Lexer.Signed, C99Lexer.Unsigned, C99Lexer.Struct, C99Lexer.Union,
                 C99Lexer.Enum, C99Lexer.Const, C99Lexer.BuiltinVaList -> true;
            case C99Lexer.Identifier -> isTypedefName(k);
            default -> false;
        };
    }

    protected boolean isTypedefDeclaration(C99Parser.DeclarationSpecifiersContext specifiers) {
        // 当声明中出现的存储类说明符的第一个为 typedef，即认为是 typedef 声明
        var storageClasses = specifiers.storageClassSpecifier();
        return !storageClasses.isEmpty() && storageClasses.get(0).Typedef() != null;
    }

    protected void declareDeclarator(C99Parser.DeclaratorContext declarator, boolean typedefDeclaration) {
        String name = declaratorIdentifier(declarator.directDeclarator());
        if (name != null) {
            names.declare(name, typedefDeclaration ? NameKind.TYPEDEF : NameKind.ORDINARY);
        }
    }

    protected void declareEnumerator(TerminalNode identifier) {
        if (identifier != null) {
            names.declare(identifier.getText(), NameKind.ORDINARY);
        }
    }

    protected void enterScope() {
        names.enterScope();
    }

    protected void exitScope() {
        names.exitScope();
    }

    protected Map<String, NameKind> popScope() {
        return names.popScope();
    }

    protected void enterFunctionBody(C99Parser.DeclaratorContext declarator) {
        declareDeclarator(declarator, false);
        // 从 Identifier 向外的第一个声明符决定函数、数组与指针
        // 只有直接定义该函数的形参作用域延续到函数体
        if (firstDerivedDeclarator(declarator) instanceof C99Parser.ParameterTypeListContext parameters
            && parameters.bindings != null) {
            names.pushScope(parameters.bindings);
        } else {
            enterScope();
        }
    }

    private static ParserRuleContext firstDerivedDeclarator(C99Parser.DeclaratorContext declarator) {
        // declarator
        //   : pointer? directDeclarator
        var derived = firstDerivedDeclarator(declarator.directDeclarator());
        return derived != null ? derived : declarator.pointer();
    }

    private static ParserRuleContext firstDerivedDeclarator(C99Parser.DirectDeclaratorContext declarator) {
        // directDeclarator
        //   : Identifier
        //   | LeftParen declarator RightParen
        //   | directDeclarator LeftParen parameterTypeList RightParen
        //   | directDeclarator LeftBracket typeQualifier* constantExpression? RightBracket
        if (declarator == null || declarator.Identifier() != null) {
            return null;
        }
        if (declarator.declarator() != null) {
            return firstDerivedDeclarator(declarator.declarator());
        }
        var inner = firstDerivedDeclarator(declarator.directDeclarator());
        if (inner != null) {
            return inner;
        }
        var parameters = declarator.parameterTypeList();
        return parameters != null ? parameters : declarator;
    }

    private static String declaratorIdentifier(C99Parser.DirectDeclaratorContext declarator) {
        // directDeclarator
        //   : Identifier
        //   | LeftParen declarator RightParen
        //   | directDeclarator LeftParen parameterTypeList RightParen
        //   | directDeclarator LeftBracket typeQualifier* constantExpression? RightBracket

        // declarator
        //   : pointer? directDeclarator
        if (declarator == null) {
            return null;
        }
        if (declarator.Identifier() != null) {
            return declarator.Identifier().getText();
        }
        if (declarator.declarator() != null) {
            return declaratorIdentifier(declarator.declarator().directDeclarator());
        }
        return declaratorIdentifier(declarator.directDeclarator());
    }
}
