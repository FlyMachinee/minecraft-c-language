parser grammar C99Parser;

// Based on the C99 standard (ISO/IEC 9899:1999)

@parser::header {
    import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.C99ParserBase;
}

options {
    tokenVocab=C99Lexer;
    superClass=C99ParserBase;
}

// Start Rule
compilationUnit:
    translationUnit? EOF
    ;

// ISO 6.4.4, Constants
constant
    : IntegerConstant
    | FloatingConstant
    | CharacterConstant
    ;

// ISO 6.5.1, Primary Expressions
primaryExpression
    : Identifier
    | constant
    | StringLiteral+
    | LeftParen expression RightParen
    | variadicBuiltinExpression
    ;

variadicBuiltinExpression
    : BuiltinVaStart LeftParen ap=assignmentExpression  Comma last=assignmentExpression RightParen # VaStartExpression
    | BuiltinVaArg   LeftParen ap=assignmentExpression  Comma argType=typeName RightParen          # VaArgExpression
    | BuiltinVaCopy  LeftParen dst=assignmentExpression Comma src=assignmentExpression RightParen  # VaCopyExpression
    | BuiltinVaEnd   LeftParen ap=assignmentExpression RightParen                                  # VaEndExpression
    ;

// ISO 6.5.2, Postfix Operators
postfixExpression
    : primaryExpression
    | postfixExpression LeftBracket expression RightBracket
    | postfixExpression LeftParen argumentExpressionList? RightParen
    | postfixExpression Dot Identifier
    | postfixExpression Arrow Identifier
    | postfixExpression PlusPlus
    | postfixExpression MinusMinus
    ;
argumentExpressionList
    : assignmentExpression (Comma assignmentExpression)*
    ;

// ISO 6.5.3, Unary Operators
unaryExpression
    : postfixExpression
    | PlusPlus unaryExpression
    | MinusMinus unaryExpression
    | unaryOperator castExpression
    | {!isTypeName()}? Sizeof unaryExpression
    | {isTypeName()}? Sizeof LeftParen typeName RightParen
    ;

unaryOperator
    : And
    | Star
    | Plus
    | Minus
    | Tilde
    | Not
    ;

// ISO 6.5.4, Cast Operators
castExpression
    : {isTypeName()}? LeftParen typeName RightParen castExpression
    | unaryExpression
    ;

// ISO 6.5.5, Multiplicative Operators
multiplicativeExpression
    : castExpression
    | multiplicativeExpression multiplicativeOperator castExpression
    ;

multiplicativeOperator
    : Star
    | Divide
    | Modulo
    ;

// ISO 6.5.6, Additive Operators
additiveExpression
    : multiplicativeExpression
    | additiveExpression additiveOperator multiplicativeExpression
    ;

additiveOperator
    : Plus
    | Minus
    ;

// ISO 6.5.7, Bitwise Shift Operators
shiftExpression
    : additiveExpression
    | shiftExpression shiftOperator additiveExpression
    ;

shiftOperator
    : LeftShift
    | RightShift
    ;

// ISO 6.5.8, Relational Operators
relationalExpression
    : shiftExpression
    | relationalExpression relationalOperator shiftExpression
    ;

relationalOperator
    : Less
    | Greater
    | LessEqual
    | GreaterEqual
    ;

// ISO 6.5.9, Equality Operators
equalityExpression
    : relationalExpression
    | equalityExpression equalityOperator relationalExpression
    ;

equalityOperator
    : Equal
    | NotEqual
    ;

// ISO 6.5.10, Bitwise AND Operator
andExpression
    : equalityExpression
    | andExpression And equalityExpression
    ;

// ISO 6.5.11, Bitwise exclusive OR Operator
exclusiveOrExpression
    : andExpression
    | exclusiveOrExpression Caret andExpression
    ;

// ISO 6.5.12, Bitwise inclusive OR Operator
inclusiveOrExpression
    : exclusiveOrExpression
    | inclusiveOrExpression Or exclusiveOrExpression
    ;

// ISO 6.5.13, Logical AND Operator
logicalAndExpression
    : inclusiveOrExpression
    | logicalAndExpression AndAnd inclusiveOrExpression
    ;

// ISO 6.5.14, Logical OR Operator
logicalOrExpression
    : logicalAndExpression
    | logicalOrExpression OrOr logicalAndExpression
    ;

// ISO 6.5.15, Conditional Operator
conditionalExpression
    : logicalOrExpression
    | logicalOrExpression Question expression Colon conditionalExpression
    ;

// ISO 6.5.16, Assignment Operators
assignmentExpression
    : conditionalExpression
    | unaryExpression assignmentOperator assignmentExpression
    ;
assignmentOperator
    : Assign
    | StarAssign
    | DivideAssign
    | ModuloAssign
    | PlusAssign
    | MinusAssign
    | LeftShiftAssign
    | RightShiftAssign
    | AndAssign
    | CaretAssign
    | OrAssign
    ;

// ISO 6.5.17, Comma Operator
expression
    : assignmentExpression
    | expression Comma assignmentExpression
    ;

// ISO 6.6, Constant Expressions
constantExpression
    : conditionalExpression
    ;

// ISO 6.7, Declarations
declaration
    : specs=declarationSpecifiers initDeclaratorList[isTypedefDeclaration($specs.ctx)]? Semicolon
    ;
declarationSpecifiers
    : (storageClassSpecifier | typeQualifier)*
      (typedefName (storageClassSpecifier | typeQualifier)*
      | typeSpecifier (storageClassSpecifier | typeQualifier | typeSpecifier)*)
    ;
initDeclaratorList[boolean typedefDeclaration]
    : initDeclarator[$typedefDeclaration] (Comma initDeclarator[$typedefDeclaration])*
    ;
initDeclarator[boolean typedefDeclaration]
    : d=declarator { declareDeclarator($d.ctx, $typedefDeclaration); } (Assign initializer)?
    ;

// ISO 6.7.1, Storage-Class Specifiers
storageClassSpecifier
    : Static
    | Extern
    | Typedef
    ;

// ISO 6.7.2, Type Specifiers
typeSpecifier
    : Void
    | BuiltinVaList
    | Char
    | Int
    | Long
    | Double
    | Signed
    | Unsigned
    | structOrUnionSpecifier
    | enumSpecifier
    ;

// ISO 6.7.2.1, Structure And Union Specifiers
structOrUnionSpecifier
    : structOrUnion Identifier? LeftBrace structDeclaration+ RightBrace
    | structOrUnion Identifier
    ;
structOrUnion
    : Struct
    | Union
    ;
structDeclaration
    : specifierQualifierList structDeclarator (Comma structDeclarator)* Semicolon
    ;
structDeclarator
    : declarator
    ;
specifierQualifierList
    : typeQualifier* (typedefName typeQualifier* | typeSpecifier (typeQualifier | typeSpecifier)*)
    ;

// ISO 6.7.2.2, Enumeration Specifiers
enumSpecifier
    : Enum Identifier? LeftBrace enumeratorList Comma? RightBrace
    | Enum Identifier
    ;
enumeratorList
    : enumerator (Comma enumerator)*
    ;
enumerator
    : Identifier (Assign constantExpression)? { declareEnumerator($ctx.Identifier()); }
    ;

// ISO 6.7.3, Type Qualifiers
typeQualifier
    : Const
    ;

// ISO 6.7.5, Declarators
declarator
    : pointer? directDeclarator
    ;
directDeclarator
    : Identifier
    | LeftParen declarator RightParen
    | directDeclarator LeftParen parameterTypeList RightParen
    | directDeclarator LeftBracket typeQualifier* constantExpression? RightBracket
    ;
pointer
    : Star typeQualifier* pointer?
    ;
parameterTypeList returns [java.util.Map<String, NameKind> bindings]
@init { enterScope(); }
    : parameterList (Comma Ellipsis)?
    ;
finally { $ctx.bindings = popScope(); }
parameterList
    : parameterDeclaration (Comma parameterDeclaration)*
    ;
parameterDeclaration
    : declarationSpecifiers (abstractDeclarator | d=declarator { declareDeclarator($d.ctx, false); })?
    ;

// ISO 6.7.6, Type Names
typeName
    : specifierQualifierList abstractDeclarator?
    ;
abstractDeclarator
    : pointer
    | pointer? directAbstractDeclarator
    ;
directAbstractDeclarator
    : LeftParen abstractDeclarator RightParen
    | { startsParameterTypeList() }? LeftParen parameterTypeList RightParen
    | directAbstractDeclarator LeftParen parameterTypeList RightParen
    | LeftBracket constantExpression? RightBracket
    | directAbstractDeclarator LeftBracket constantExpression? RightBracket
    ;

// ISO 6.7.7, Type Definitions
typedefName
    : { isTypedefName() }? Identifier
    ;

// ISO 6.7.8, Initialization
initializer
    : assignmentExpression
    | LeftBrace initializerList Comma? RightBrace
    ;
initializerList
    : designationInitializer (Comma designationInitializer)*
    ;
designationInitializer // rewrote
    : (designator+ Assign)? initializer
    ;
designator
    : LeftBracket constantExpression RightBracket
    | Dot Identifier
    ;

// ISO 6.8, Statements and Blocks
statement
    : labeledStatement
    | compoundStatement[true]
    | expressionStatement
    | selectionStatement
    | iterationStatement
    | jumpStatement
    ;

// ISO 6.8.1, Labeled Statements
labeledStatement
    : Identifier Colon statement
    | Case constantExpression Colon statement
    | Default Colon statement
    ;

// ISO 6.8.2, Compound Statements
compoundStatement[boolean nestedScope]
@init { if ($nestedScope) enterScope(); }
    : LeftBrace blockItemList? RightBrace
    ;
finally { if ($nestedScope) exitScope(); }
blockItemList:
    blockItem+
    ;
blockItem
    : declaration
    | statement
    ;

// ISO 6.8.3, Expression and Null Statements
expressionStatement
    : expression? Semicolon
    ;

// ISO 6.8.4, Selection Statements
selectionStatement
    : If LeftParen { enterScope(); } expression RightParen
      { enterScope(); } statement { exitScope(); }
      (Else { enterScope(); } statement { exitScope(); })?
      { exitScope(); }
    | Switch LeftParen { enterScope(); } expression RightParen
      { enterScope(); } statement { exitScope(); }
      { exitScope(); }
    ;

// ISO 6.8.5, Iteration Statements
iterationStatement
    : While LeftParen { enterScope(); } expression RightParen
      { enterScope(); } statement { exitScope(); }
      { exitScope(); }
    | Do { enterScope(); } statement { exitScope(); } While LeftParen
      { enterScope(); } expression RightParen Semicolon { exitScope(); }
    | For LeftParen
      { enterScope(); }
      init=expression? Semicolon cond=expression? Semicolon step=expression? RightParen statement
      { exitScope(); }
    | For LeftParen
      { enterScope(); }
      declaration cond=expression? Semicolon step=expression? RightParen statement
      { exitScope(); }
    ;

// ISO 6.8.6, Jump Statements
jumpStatement
    : Goto Identifier Semicolon
    | Continue Semicolon
    | Break Semicolon
    | Return expression? Semicolon
    ;

// ISO 6.9, External Definitions
translationUnit
    : externalDeclaration+
    ;
externalDeclaration
    : functionDefinition
    | declaration
    ;

// ISO 6.9.1, Function Definitions
functionDefinition
locals [boolean declaratorNoError]
    : declarationSpecifiers d=declarator
      { enterFunctionBody($d.ctx); $declaratorNoError = true; }
      compoundStatement[false]
    ;
finally { if ($ctx.declaratorNoError) exitScope(); }
