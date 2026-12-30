package codacy.cppcheck

import play.api.libs.json.{JsArray, Json}
import better.files._
import better.files

import scala.xml.{Elem, XML}
import scala.sys.process._

object DocGenerator {

  case class Ruleset(patternId: String, level: String, title: String, description: String)

  def main(args: Array[String]): Unit = {
    val rules = (for {
      file <- File.temporaryFile()
      javaFile = file.toJava
      _ = assert("docker run -i --entrypoint cppcheck codacy-cppcheck-base:latest --errorlist".#>(javaFile).! == 0)
      res = getRules(javaFile)
    } yield res).get()
    createPatternsAndDescriptionFile(rules)
  }

  private val misraTitles = Map(
    "1.1" -> "The program shall contain no violations of the standard C syntax and constraints, and shall not exceed the implementation's translation limits",
    "1.2" -> "Language extensions should not be used",
    "1.3" -> "There shall be no occurrence of undefined or critical unspecified behaviour",
    "1.4" -> "Emergent language features shall not be used",
    "2.1" -> "A project shall not contain unreachable code",
    "2.2" -> "There shall be no dead code",
    "2.3" -> "A project should not contain unused type declarations",
    "2.4" -> "A project should not contain unused tag declarations",
    "2.5" -> "A project should not contain unused macro declarations",
    "2.6" -> "A function should not contain unused label declarations",
    "2.7" -> "There should be no unused parameters in functions",
    "3.1" -> "The character sequences /* and // shall not be used within a comment",
    "3.2" -> "Line-splicing shall not be used in // comments",
    "4.1" -> "Octal and hexadecimal escape sequences shall be terminated",
    "4.2" -> "Trigraphs should not be used",
    "5.1" -> "External identifiers shall be distinct",
    "5.2" -> "Identifiers declared in the same scope and name space shall be distinct",
    "5.3" -> "An identifier declared in an inner scope shall not hide an identifier declared in an outer scope",
    "5.4" -> "Macro identifiers shall be distinct",
    "5.5" -> "Identifiers shall be distinct from macro names",
    "5.6" -> "A typedef name shall be a unique identifier",
    "5.7" -> "A tag name shall be a unique identifier",
    "5.8" -> "Identifiers that define objects or functions with external linkage shall be unique",
    "5.9" -> "Identifiers that define objects or functions with internal linkage should be unique",
    "6.1" -> "Bit-fields shall only be declared with an appropriate type",
    "6.2" -> "Single-bit named bit fields shall not be of a signed type",
    "7.1" -> "Octal constants shall not be used",
    "7.2" -> "A 'u' or 'U' suffix shall be applied to all integer constants that are represented in an unsigned type",
    "7.3" -> "The lowercase character 'l' shall not be used in a literal suffix",
    "7.4" -> "A string literal shall not be assigned to an object unless the object's type is 'pointer to const- qualified char'",
    "8.1" -> "Types shall be explicitly specified",
    "8.2" -> "Function types shall be in prototype form with named parameters",
    "8.3" -> "All declarations of an object or function shall use the same names and type qualifiers",
    "8.4" -> "A compatible declaration shall be visible when an object or function with external linkage is defined",
    "8.5" -> "An external object or function shall be declared once in one and only one file",
    "8.6" -> "An identifier with external linkage shall have exactly one external definition",
    "8.7" -> "Functions and objects should not be defined with external linkage if they are referenced in only one translation unit",
    "8.8" -> "The static storage class specifier shall be used in all declarations of objects and functions that have internal linkage",
    "8.9" -> "An object should be defined at block scope if its identifier only appears in a single function",
    "8.10" -> "An inline function shall be declared with the static storage class",
    "8.11" -> "When an array with external linkage is declared, its size should be explicitly specified",
    "8.12" -> "Within an enumerator list, the value of an implicitly-specified enumeration constant shall be unique",
    "8.13" -> "A pointer should point to a const-qualified type whenever possible",
    "8.14" -> "The restrict type qualifier shall not be used",
    "9.1" -> "The value of an object with automatic storage duration shall not be read before it has been set",
    "9.2" -> "The initializer for an aggregate or union shall be enclosed in braces",
    "9.3" -> "Arrays shall not be partially initialized",
    "9.4" -> "An element of an object shall not be in initialized more than once",
    "9.5" -> "Where designated initializers are used to initialize an array object the size of the array shall be specified explicitly",
    "10.1" -> "Operands shall not be of an inappropriate essential type",
    "10.2" -> "Expressions of essentially character type shall not be used inappropriately in addition and subtraction operations",
    "10.3" -> "The value of an expression shall not be assigned to an object with a narrower essential type or of a different essential type category",
    "10.4" -> "Both operands of an operator in which the usual arithmetic conversions are performed shall have the same essential type category",
    "10.5" -> "The value of an expression should not be cast to an inappropriate essential type",
    "10.6" -> "The value of a composite expression shall not be assigned to an object with wider essential type",
    "10.7" -> "If a composite expression is used as one operand of an operator in which the usual arithmetic conversions are performed then the other operand shall not have wider essential type",
    "10.8" -> "The value of a composite expression shall not be cast to a different essential type category or a wider essential type",
    "11.1" -> "Conversions shall not be performed between a pointer to a function and any other type",
    "11.2" -> "Conversions shall not be performed between a pointer to an incomplete type and any other type",
    "11.3" -> "A cast shall not be performed between a pointer to object type and a pointer to a different object type",
    "11.4" -> "A conversion should not be performed between a pointer to object and an integer type",
    "11.5" -> "A conversion should not be performed from pointer to void into pointer to object",
    "11.6" -> "A cast shall not be performed between pointer to void and an arithmetic type",
    "11.7" -> "A cast shall not be performed between pointer to object and a non-integer arithmetic type",
    "11.8" -> "A cast shall not remove any const or volatile qualification from the type pointed to by a pointer",
    "11.9" -> "The macro NULL shall be the only permitted form of integer null pointer constant",
    "12.1" -> "The precedence of operators within expressions should be made explicit",
    "12.2" -> "The right hand operand of a shift operator shall lie in the range zero to one less than the width in bits of the essential type of the left hand operand",
    "12.3" -> "The comma operator should not be used",
    "12.4" -> "Evaluation of constant expressions should not lead to unsigned integer wrap-around",
    "12.5" -> "The sizeof operator shall not have an operand which is a function parameter declared as 'array of type'",
    "13.1" -> "Initializer lists shall not contain persistent side effects",
    "13.2" -> "The value of an expression and its persistent side effects shall be the same under all permitted evaluation orders",
    "13.3" -> "A full expression containing an increment (++) or decrement (--) operator should have no other potential side effects other than that caused by the increment or decrement operator",
    "13.4" -> "The result of an assignment operator should not be used",
    "13.5" -> "The right hand operand of a logical && or '' operator shall not contain persistent side effects",
    "13.6" -> "The operand of the sizeof operator shall not contain any expression which has potential side effects",
    "14.1" -> "A loop counter shall not have essentially floating type",
    "14.2" -> "A for loop shall be well-formed",
    "14.3" -> "Controlling expressions shall not be invariant",
    "14.4" -> "The controlling expression of an if statement and the controlling expression of an iteration-statement shall have essentially Boolean type",
    "15.1" -> "The goto statement should not be used",
    "15.2" -> "The goto statement shall jump to a label declared later in the same function",
    "15.3" -> "Any label referenced by a goto statement shall be declared in the same block, or in any block enclosing the goto statement",
    "15.4" -> "There should be no more than one break or goto statement used to terminate any iteration statement",
    "15.5" -> "A function should have a single point of exit at the end",
    "15.6" -> "The body of an iteration-statement or a selection-statement shall be a compound-statement",
    "15.7" -> "All if ... else if constructs shall be terminated with an else statement",
    "16.1" -> "All switch statements shall be well-formed",
    "16.2" -> "A switch label shall only be used when the most closely-enclosing compound statement is the body of a switch statement",
    "16.3" -> "An unconditional break statement shall terminate every switch-clause",
    "16.4" -> "Every switch statement shall have a default label",
    "16.5" -> "A default label shall appear as either the first or the last switch label of a switch statement",
    "16.6" -> "Every switch statement shall have at least two switch-clauses",
    "16.7" -> "A switch-expression shall not have essentially Boolean type",
    "17.1" -> "The features of <stdarg.h> shall not be used",
    "17.2" -> "Functions shall not call themselves, either directly or indirectly",
    "17.3" -> "A function shall not be declared implicitly",
    "17.4" -> "All exit paths from a function with non-void return type shall have an explicit return statement with an expression",
    "17.5" -> "The function argument corresponding to a parameter declared to have an array type shall have an appropriate number of elements",
    "17.6" -> "The declaration of an array parameter shall not contain the static keyword between the [ ]",
    "17.7" -> "The value returned by a function having non-void return type shall be used",
    "17.8" -> "A function parameter should not be modified",
    "18.1" -> "A pointer resulting from arithmetic on a pointer operand shall address an element of the same array as that pointer operand",
    "18.2" -> "Subtraction between pointers shall only be applied to pointers that address elements of the same array",
    "18.3" -> "The relational operators >, >=, < and <= shall not be applied to objects of pointer type except where they point into the same object",
    "18.4" -> "The +, -, += and -= operators should not be applied to an expression of pointer type",
    "18.5" -> "Declarations should contain no more than two levels of pointer nesting",
    "18.6" -> "The address of an object with automatic storage shall not be copied to another object that persists after the first object has ceased to exist",
    "18.7" -> "Flexible array members shall not be declared",
    "18.8" -> "Variable-length array types shall not be used",
    "19.1" -> "An object shall not be assigned or copied to an overlapping object",
    "19.2" -> "The union keyword should not be used",
    "20.1" -> "#include directives should only be preceded by preprocessor directives or comments",
    "20.2" -> "The ', \" or \\ characters and the /* or // character sequences shall not occur in a header file name",
    "20.3" -> "The #include directive shall be followed by either a <filename> or \"filename\" sequence",
    "20.4" -> "A macro shall not be defined with the same name as a keyword",
    "20.5" -> "#undef should not be used",
    "20.6" -> "Tokens that look like a preprocessing directive shall not occur within a macro argument",
    "20.7" -> "Expressions resulting from the expansion of macro parameters shall be enclosed in parentheses",
    "20.10" -> "The # and ## preprocessor operators should not be used ",
    "20.13" -> "A line whose first token is # shall be a valid preprocessing directive",
    "20.14" -> "All #else, #elif and #endif preprocessor directives shall reside in the same file as the #if, #ifdef or #ifndef",    
    "21.3" -> "The memory allocation and deallocation functions of <stdlib.h> shall not be used",
    "21.4" -> "The standard header file <setjmp.h> shall not be used",
    "21.5" -> "The standard header file <signal.h> shall not be used",
    "21.6" -> "The Standard Library input/output routines shall not be used",
    "21.7" -> "The Standard Library functions atof, atoi, atol and atoll of <stdlib.h> shall not be used",
    "21.8" -> "The Standard Library termination functions of <stdlib.h> shall not be used",
    "21.9" -> "The library functions bsearch and qsort of <stdlib.h> shall not be used",
    "21.10" -> "The Standard Library time and date functions shall not be used",
    "21.11" -> "The standard header file <tgmath.h> shall not be used",
    "21.12" -> "The exception handling features of <fenv.h> should not be used",
    "21.13" -> "Any value passed to a function in <ctype.h> shall be representable as an unsigned char or be the value EOF",
    "21.14" -> "The Standard Library function memcmp shall not be used to compare null terminated strings",
    "21.15" -> "The pointer arguments to the Standard Library functions memcpy, memmove and memcmp shall be pointers to qualified or unqualified versions of compatible types",
    "21.16" -> "The pointer arguments to the Standard Library function memcmp shallpoint to either a pointer type, an essentially signed type, an essentially unsigned type, an essentially Boolean type or an essentially enum type",
    "21.17" -> "Use of the string handling functions from <string.h> shall not resultin accesses beyond the bounds of the objects referenced by their pointer parameters",
    "21.18" -> "The size_t argument passed to any function in <string.h> shall have an appropriate value",
    "21.19" -> "The pointers returned by the Standard Library functions localeconv, getenv, setlocale or, strerror shall only be used as if they have pointer to const-qualified type",
    "21.20" -> "The pointer returned by the Standard Library functions asctime, ctime, gmtime, localtime, localeconv, getenv, setlocale or strerror shall not be used following a subsequent call to the same function",
    "21.21" -> "The standard library function system of <stdlib.h> shall not be used",
    "22.1" -> "All resources obtained dynamically by means of Standard Library functions shall be explicitly released",
    "22.2" -> "A block of memory shall only be freed if it was allocated by means of a Standard Library function",
    "22.3" -> "The same file shall not be open for read and write access at the same time on different streams",
    "22.4" -> "There shall be no attempt to write to a stream which has been opened as read-only",
    "22.5" -> "A pointer to a FILE object shall not be dereferenced",
    "22.6" -> "The value of a pointer to a FILE shall not be used after the associated stream has been closed",
    "22.7" -> "The macro EOF shall only be compared with the unmodified return value from any Standard Library function capable of returning EOF",
    "22.8" -> "The value of errno shall be set to zero prior to a call to an errno-setting-function",
    "22.9" -> "The value of errno shall be tested against zero after calling an errno-setting-function",
    "22.10" -> "The value of errno shall only be tested when the last function to be called was an errno-setting-function"
  )

  private val misraDescriptions = Map(
    "3.1" -> "Flags the character sequences /* and // inside a comment, which can hide code or end the comment early.",
    "4.1" -> "Flags octal and hexadecimal escape sequences that are not terminated, so they do not run into the characters that follow.",
    "10.4" -> "Flags binary operators whose operands have different essential type categories, such as signed and unsigned, or integer and floating point.",
    "11.5" -> "Flags a conversion from a pointer to void into a pointer to an object type, which can hide alignment or type mistakes.",
    "15.5" -> "Flags functions with more than one point of exit. A single exit point makes control flow easier to follow.",
    "15.6" -> "Flags if, else, loop and switch bodies that are not wrapped in braces, which makes it easy to add code outside the intended block.",
    "17.7" -> "Flags calls to non-void functions whose return value is ignored, because errors may go unnoticed.",
    "20.1" -> "Flags #include directives that come after other code. Includes should appear at the top of the file.",
    "21.3" -> "Flags use of malloc, calloc, realloc and free. Manual dynamic memory management is a common source of leaks and undefined behaviour.",
    "21.4" -> "Flags use of the <setjmp.h> header. longjmp skips normal cleanup and makes control flow hard to follow.",
    "13.6" -> "Flags sizeof operands that contain side effects, such as increments or function calls, because sizeof does not evaluate them.",
    "7.1" -> "Flags octal constants such as 010, which are easy to confuse with decimal numbers.",
    "14.3" -> "Flags controlling expressions that are always true or always false, which usually means dead or endless code.",
    "21.9" -> "Flags use of bsearch and qsort from <stdlib.h>, whose comparison callbacks are a common source of errors.",
    "19.2" -> "Flags use of union. Unions share memory between members, so reading the wrong member is easy to do by mistake.",
    "15.1" -> "Flags goto statements, which make control flow hard to follow.",
    "11.6" -> "Flags casts between void pointers and arithmetic types, which can lose information or hide mistakes.",
    "18.6" -> "Flags the address of a local object being stored in an object that outlives it, which leaves a dangling pointer.",
    "22.1" -> "Flags dynamically obtained resources, such as memory or file handles, that are never released.",
    "18.8" -> "Flags variable-length arrays, whose size is decided at run time and can overflow the stack.",
    "21.6" -> "Flags use of the stdio input and output routines, which are hard to use safely and are often unnecessary in embedded code.",
    "2.2" -> "Flags code whose result has no effect, such as expressions or assignments that are never used.",
    "17.6" -> "Flags the static keyword inside the brackets of an array parameter. It requires a minimum number of elements that callers may not provide.",
    "13.4" -> "Flags the value of an assignment being used as a condition or operand, which is often a mistyped comparison.",
    "14.2" -> "Flags for loops whose clauses do not follow a simple structure, such as a loop counter changed inside the body.",
    "21.7" -> "Flags use of atof, atoi, atol and atoll. They return 0 on error, so invalid input cannot be told apart from a valid zero. Prefer the strto* functions.",
    "7.3" -> "Flags a lowercase l used as a literal suffix, which looks like the digit 1.",
    "17.1" -> "Flags use of the <stdarg.h> features, such as variadic functions, which are not type safe.",
    "5.5" -> "Flags identifiers that have the same name as a macro, since the preprocessor will replace them.",
    "10.6" -> "Flags assignments of a composite expression to an object with a wider essential type, where an intermediate overflow may go unnoticed.",
    "13.5" -> "Flags the right operand of && or || that has side effects, since it may not run depending on the left operand.",
    "22.6" -> "Flags use of a FILE pointer after its stream has been closed.",
    "2.1" -> "Flags code that can never be executed, such as statements after a return.",
    "20.13" -> "Flags lines starting with # that are not valid preprocessing directives.",
    "18.2" -> "Flags subtracting two pointers that do not point into the same array.",
    "18.3" -> "Flags relational comparisons (<, <=, > and >=) between pointers that do not point into the same object.",
    "16.4" -> "Flags switch statements without a default label, so unexpected values are not handled.",
    "20.4" -> "Flags macros that share a name with a C keyword, which leads to unexpected behaviour.",
    "2.6" -> "Flags labels that are declared but never used.",
    "16.7" -> "Flags a switch controlling expression of essentially Boolean type, which is rarely meaningful.",
    "17.5" -> "Flags calls that pass an array with fewer elements than the array parameter declares.",
    "20.7" -> "Flags macro parameters used without parentheses, which can change the meaning of the expanded expression.",
    "10.1" -> "Flags operands whose essential type is not appropriate for the operator, such as bitwise operators on floating point values.",
    "17.8" -> "Flags modification of a function parameter inside the function body. Use a local variable instead.",
    "8.12" -> "Flags enumerator lists where an implicitly assigned value repeats an earlier one.",
    "8.14" -> "Flags use of the restrict qualifier, which promises no aliasing and is easy to violate.",
    "20.5" -> "Flags use of #undef, which makes macro definitions harder to track.",
    "14.1" -> "Flags loop counters of floating point type, whose rounding can make the number of iterations unexpected.",
    "21.11" -> "Flags use of <tgmath.h>, whose type-generic macros are hard to use correctly.",
    "16.5" -> "Flags a default label that is neither the first nor the last label of a switch statement.",
    "17.2" -> "Flags functions that call themselves, directly or indirectly, since recursion can exhaust the stack.",
    "12.3" -> "Flags use of the comma operator, which makes evaluation order and intent harder to read.",
    "20.6" -> "Flags tokens that look like preprocessing directives inside macro arguments, where they are not handled as directives.",
    "11.3" -> "Flags casts between pointers to different object types, which can break aliasing and alignment rules.",
    "18.7" -> "Flags flexible array members, whose size is not fixed and can be hard to use correctly.",
    "16.3" -> "Flags switch clauses that do not end with an unconditional break, which may cause an unintended fall-through.",
    "18.1" -> "Flags pointer arithmetic whose result may fall outside the array the pointer refers to.",
    "13.2" -> "Flags expressions whose result depends on the order in which their side effects are evaluated.",
    "20.14" -> "Flags #else, #elif or #endif directives that are in a different file from the matching #if, which makes conditional code hard to follow.",
    "16.2" -> "Flags switch labels placed inside a nested compound statement, where they are easy to miss or unreachable.",
    "1.3" -> "Flags code that depends on undefined or unspecified behaviour, such as signed integer overflow or reading uninitialized memory.",
    "5.1" -> "Flags external identifiers that are not distinct within the first 31 characters, since linkers may not tell them apart.",
    "22.4" -> "Flags attempts to write to a stream that was opened as read-only.",
    "5.4" -> "Flags macro names that are not distinct from each other within the first 63 characters.",
    "21.5" -> "Flags use of <signal.h>, whose signal handling behaviour is largely implementation defined.",
    "18.5" -> "Flags declarations with more than two levels of pointer indirection, which are hard to read and maintain.",
    "12.2" -> "Flags shift amounts that are negative or not smaller than the width in bits of the left operand type.",
    "20.2" -> "Flags special characters in header file names, such as quotes or comment markers, which have undefined behaviour.",
    "15.3" -> "Flags goto statements that jump to a label outside the block of the goto or an enclosing block.",
    "12.4" -> "Flags constant expressions that wrap around in unsigned arithmetic, which may hide a mistake.",
    "5.2" -> "Flags identifiers declared more than once in the same scope and name space.",
    "9.5" -> "Flags designated initializers for arrays where the array size is not stated explicitly.",
    "21.10" -> "Flags use of the time and date functions from <time.h>, whose results depend on the environment.",
    "11.8" -> "Flags casts that remove const or volatile qualifiers from the type a pointer refers to.",
    "20.3" -> "Flags #include directives that are not followed by a header name in angle brackets or quotes.",
    "8.11" -> "Flags external arrays declared without an explicit size.",
    "8.3" -> "Flags declarations of the same object or function that use different names or type qualifiers.",
    "15.7" -> "Flags if ... else if chains that have no final else.",
    "16.6" -> "Flags switch statements with fewer than two clauses, which an if statement expresses more clearly.",
    "14.4" -> "Flags if and loop conditions that are not Boolean, such as plain pointers or integers.",
    "22.2" -> "Flags memory being freed that was not allocated by a standard library function.",
    "13.1" -> "Flags initializer lists that contain side effects.",
    "2.4" -> "Flags tag declarations, such as struct or enum tags, that are never used.",
    "10.8" -> "Flags casts of composite expressions to a different essential type category or to a wider essential type.",
    "11.7" -> "Flags casts between pointers and non-integer arithmetic types, such as floating point.",
    "13.3" -> "Flags increment or decrement operators combined with other side effects in the same full expression.",
    "20.10" -> "Flags use of the # and ## preprocessing operators, which are hard to read and debug.",
    "18.4" -> "Flags the +, -, += and -= operators applied to pointer expressions, which are error prone.",
    "11.9" -> "Flags integer null pointer constants that are not written as NULL.",
    "12.1" -> "Flags expressions that mix operators without parentheses, where precedence is easy to misread.",
    "5.3" -> "Flags identifiers in an inner scope that hide an identifier from an outer scope.",
    "21.8" -> "Flags use of abort, exit and similar termination functions from <stdlib.h>, which skip normal cleanup.",
    "15.2" -> "Flags goto statements that jump to a label declared later in the same function.",
    "11.4" -> "Flags casts between pointers to objects and integer types, which can break alignment and portability.",
  )


  private def generatePatterns(rules: Seq[Ruleset]): JsArray = {
    val defaultPatterns = Set(
      "AssignmentAddressToInteger",
      "AssignmentIntegerToAddress",
      "CastAddressToIntegerAtReturn",
      "CastIntegerToAddressAtReturn",
      "ConfigurationNotChecked",
      "IOWithoutPositioning",
      "StlMissingComparison",
      "arithOperationsOnVoidPointer",
      "arrayIndexOutOfBounds",
      "arrayIndexOutOfBoundsCond",
      "arrayIndexThenCheck",
      "assertWithSideEffect",
      "assignBoolToPointer",
      "assignIfError",
      "assignmentInAssert",
      "autoVariables",
      "autovarInvalidDeallocation",
      "badBitmaskCheck",
      "boostForeachError",
      "bufferAccessOutOfBounds",
      "catchExceptionByValue",
      "charBitOp",
      "charLiteralWithCharPtrCompare",
      "checkCastIntToCharAndBack",
      "clarifyCalculation",
      "clarifyCondition",
      "clarifyStatement",
      "commaSeparatedReturn",
      "compareBoolExpressionWithInt",
      "comparisonError",
      "comparisonFunctionIsAlwaysTrueOrFalse",
      "comparisonOfBoolWithBoolError",
      "comparisonOfFuncReturningBoolError",
      "comparisonOfTwoFuncsReturningBoolError",
      "constStatement",
      "copyCtorPointerCopying",
      "coutCerrMisusage",
      "cstyleCast",
      "deallocDealloc",
      "deallocret",
      "deallocuse",
      "derefInvalidIterator",
      "doubleFree",
      "duplInheritedMember",
      "duplicateBreak",
      "duplicateExpression",
      "duplicateExpressionTernary",
      "eraseDereference",
      "exceptDeallocThrow",
      "exceptRethrowCopy",
      "exceptThrowInDestructor",
      "fflushOnInputStream",
      "ignoredReturnValue",
      "incorrectLogicOperator",
      "incorrectStringBooleanError",
      "incorrectStringCompare",
      "incrementboolean",
      "integerOverflow",
      "invalidFunctionArg",
      "invalidFunctionArgBool",
      "invalidIterator1",
      "invalidLengthModifierError",
      "invalidPointerCast",
      "invalidPrintfArgType_float",
      "invalidPrintfArgType_n",
      "invalidPrintfArgType_p",
      "invalidPrintfArgType_s",
      "invalidPrintfArgType_sint",
      "invalidPrintfArgType_uint",
      "invalidScanfArgType_float",
      "invalidScanfArgType_int",
      "invalidScanfArgType_s",
      "invalidScanfFormatWidth",
      "invalidscanf",
      "knownConditionTrueFalse",
      "leakNoVarFunctionCall",
      "leakReturnValNotUsed",
      "literalWithCharPtrCompare",
      "mallocOnClassError",
      "mallocOnClassWarning",
      "memleak",
      "memleakOnRealloc",
      "memsetClass",
      "memsetClassFloat",
      "memsetClassReference",
      "memsetFloat",
      "memsetValueOutOfRange",
      "memsetZeroBytes",
      "mismatchAllocDealloc",
      "mismatchSize",
      "mismatchingBitAnd",
      "mismatchingContainers",
      "missingInclude",
      "missingIncludeSystem",
      "moduloAlwaysTrueFalse",
      "multiCondition",
      "nanInArithmeticExpression",
      "negativeIndex",
      "noConstructor",
      "noCopyConstructor",
      "noExplicitConstructor",
      "nullPointer",
      "nullPointerDefaultArg",
      "nullPointerRedundantCheck",
      "operatorEq",
      "operatorEqMissingReturnStatement",
      "operatorEqRetRefThis",
      "operatorEqShouldBeLeftUnimplemented",
      "operatorEqToSelf",
      "operatorEqVarError",
      "oppositeInnerCondition",
      "passedByValue",
      "pointerArithBool",
      "pointerLessThanZero",
      "pointerOutOfBounds",
      "pointerPositive",
      "pointerSize",
      "postfixOperator",
      "preprocessorErrorDirective",
      "publicAllocationError",
      "raceAfterInterlockedDecrement",
      "readWriteOnlyFile",
      "redundantAssignInSwitch",
      "redundantAssignment",
      "redundantCondition",
      "redundantCopy",
      "redundantCopyInSwitch",
      "redundantIfRemove",
      "redundantPointerOp",
      "resourceLeak",
      "returnAddressOfAutoVariable",
      "returnAddressOfFunctionParameter",
      "returnLocalVariable",
      "returnReference",
      "returnTempReference",
      "seekOnAppendedFile",
      "selfAssignment",
      "selfInitialization",
      "shiftNegative",
      "shiftTooManyBits",
      "signConversion",
      "sizeofCalculation",
      "sizeofDereferencedVoidPointer",
      "sizeofDivisionMemfunc",
      "sizeofVoid",
      "sizeofsizeof",
      "sizeofwithnumericparameter",
      "sizeofwithsilentarraypointer",
      "sprintfOverlappingData",
      "staticStringCompare",
      "stlBoundaries",
      "stlIfFind",
      "stlIfStrFind",
      "stlOutOfBounds",
      "stlSize",
      "stlcstr",
      "stlcstrParam",
      "stlcstrReturn",
      "strPlusChar",
      "stringCompare",
      "stringLiteralWrite",
      "thisSubtraction",
      "throwInNoexceptFunction",
      "toomanyconfigs",
      "truncLongCastAssignment",
      "truncLongCastReturn",
      "unassignedVariable",
      "uninitMemberVar",
      "uninitStructMember",
      "uninitdata",
      "uninitstring",
      "uninitvar",
      "unpreciseMathCall",
      "unreachableCode",
      "unreadVariable",
      "unsafeClassCanLeak",
      "unsignedLessThanZero",
      "unsignedPositive",
      "unusedAllocatedMemory",
      "unusedLabel",
      "unusedScopedObject",
      "unusedStructMember",
      "useClosedFile",
      "useInitializationList",
      "uselessAssignmentArg",
      "uselessAssignmentPtrArg",
      "uselessCallsCompare",
      "uselessCallsEmpty",
      "uselessCallsRemove",
      "uselessCallsSubstr",
      "uselessCallsSwap",
      "va_end_missing",
      "va_list_usedBeforeStarted",
      "va_start_referencePassed",
      "va_start_subsequentCalls",
      "va_start_wrongParameter",
      "varFuncNullUB",
      "variableScope",
      "virtualDestructor",
      "writeReadOnlyFile",
      "wrongPipeParameterSize",
      "wrongPrintfScanfArgNum",
      "wrongPrintfScanfParameterPositionError",
      "wrongmathcall",
      "zerodiv",
      "zerodivcond"
    )

    val codacyPatterns = rules.map { rule =>
      val category: String =
        if (rule.level.startsWith("error") ||
          rule.level.startsWith("warning") ||
          rule.level.startsWith("portability")) {
          "ErrorProne"
        } else if (rule.level.startsWith("performance")) {
          "Performance"
        } else {
          "CodeStyle"
        }

      val level: String =
        if (rule.level.startsWith("warning") ||
          rule.level.startsWith("portability") ||
          rule.level.startsWith("performance")) {
          "Warning"
        } else if (rule.level.startsWith("error")) {
          "Error"
        } else {
          "Info"
        }

      Json.obj(
        "patternId" -> rule.patternId,
        "level" -> level,
        "category" -> category,
        "enabled" -> defaultPatterns.contains(rule.patternId)
      )

    }
    Json.parse(Json.toJson(codacyPatterns).toString).as[JsArray]
  }

  private def generateDescriptions(rules: Seq[Ruleset]): JsArray = {
    val codacyPatternsDescs = rules.map { rule =>
      Json.obj(
        "patternId" -> rule.patternId,
        "title" -> Json.toJsFieldJsValueWrapper(rule.title),
        "description" -> Json.toJsFieldJsValueWrapper(truncateText(rule.description, 495)),
        "timeToFix" -> 5
      )
    }

    Json.parse(Json.toJson(codacyPatternsDescs).toString).as[JsArray]
  }

  private def getRules(file: java.io.File): Seq[Ruleset] = {
    val outputXML: Elem = XML.loadFile(file)
    (outputXML \\ "errors" \\ "error").map { r =>
      Ruleset((r \ "@id").text, (r \ "@severity").text, (r \ "@msg").text, (r \ "@verbose").text)
    }
  }

  private def createPatternsAndDescriptionFile(rules: Seq[DocGenerator.Ruleset]): Unit = {
    val repoRoot: files.File = File(".")
    val docsRoot: files.File = File(repoRoot, "docs")
    val patternsFile: files.File = File(docsRoot, "patterns.json")
    val descriptionsRoot: files.File = File(docsRoot, "description")
    val descriptionsFile: files.File =
      File(descriptionsRoot, "description.json")

    val patterns: String = getPatterns(rules)
    val descriptions: String = getDescriptions(rules)

    patternsFile.write(s"${patterns}${System.lineSeparator}")
    descriptionsFile.write(s"${descriptions}${System.lineSeparator}")
  }

  private def misraPatternId(rule: String): String = s"misra-c2012-$rule"

  private def getMisraPatterns(): JsArray = {
    val misraPatterns = getMisraRules.map { rule =>
      Json.obj("patternId" -> misraPatternId(rule), "level" -> "Warning", "category" -> "ErrorProne")
    }

    Json.parse(Json.toJson(misraPatterns).toString).as[JsArray]
  }

  private def getMisraRules(): Seq[String] = {
    val misraRulesLines = File("addons/misra_rules.txt").lines
    misraRulesLines.filter(_.startsWith("Rule ")).map(_.stripPrefix("Rule ")).toSeq
  }

  private def getMisraDescription(): JsArray = {
    val misraDescriptionEntries = getMisraRules.map { rule =>
      Json.obj(
        "patternId" -> misraPatternId(rule),
        "title" -> Json.toJsFieldJsValueWrapper(misraTitles(rule)),
        "description" -> Json.toJsFieldJsValueWrapper(misraDescriptions(rule)),
        "timeToFix" -> 5
      )
    }

    Json.parse(Json.toJson(misraDescriptionEntries).toString).as[JsArray]
  }

  private def getAddonPatterns(): JsArray = {
    val patternsJson = File("addons/patterns.json").contentAsString
    (Json.parse(patternsJson) \ "patterns").as[JsArray] ++ getMisraPatterns()
  }

  private def getAddonDescription(): JsArray = {
    val descriptionJson = File("addons/description/description.json").contentAsString
    Json.parse(descriptionJson).as[JsArray] ++ getMisraDescription()
  }

  private def getPatterns(rules: Seq[DocGenerator.Ruleset]): String = {
    Json.prettyPrint(
      Json.obj(
        "name" -> "cppcheck",
        "version" -> Versions.cppcheckVersion,
        "patterns" -> (Json
          .parse(Json.toJson(generatePatterns(rules)).toString)
          .as[JsArray] ++ getAddonPatterns())
      )
    )
  }

  private def getDescriptions(rules: Seq[DocGenerator.Ruleset]): String = {
    Json.prettyPrint(
      Json
        .parse(Json.toJson(generateDescriptions(rules)).toString)
        .as[JsArray] ++ getAddonDescription()
    )
  }

  private def truncateText(description: String, maxCharacters: Int): String = {
    if (description.length > maxCharacters) {
      description
        .take(maxCharacters)
        .split("\\.")
        .dropRight(1)
        .mkString(".") + "."
    } else {
      description
    }
  }
}
