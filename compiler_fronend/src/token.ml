module StringSet = Set.Make(String)

type binaryOperator = 
  | Add
  | Subtract
  | Multiply
  | Divide
  | Modulo
  | EqualTo
  | NotEqualTo
  | LessThan
  | GreaterThan
  | LessThanOrEqualTo
  | GreaterThanOrEqualTo
  | And
  | Or

type unaryOperator =
  | Minus

type value = 
  | IntValue of int
  | FloatValue of float
  | StringValue of string
  | ArrayValue of value list
  | None

type token = 
  | Value of value
  | BinaryOperator of binaryOperator
  | UnaryOperator of unaryOperator
  | Keyword of string
  | Identifier of string
  | ParenOpen
  | ParenClose
  | BraceOpen
  | BraceClose
  | Semicolon
  | Comma
  | Colon
  | Dot
  | DoubleDot
  | Assign


let keyword_set = StringSet.of_list [
    "program"; "begin"; "end"; "exit";
    "const"; "var"; "of";
    "function"; "procedure";
    "if"; "then"; "else";
    "while"; "do"; "break";
    "for"; "to"; "downto"; 
    "readln"; "writeln";
    "div"; "mod"; "write";
    "integer"; "array";
    "true"; "false";
    "and"; "or"; "not";
    "forward";
  ]


