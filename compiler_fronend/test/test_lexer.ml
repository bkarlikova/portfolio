open OUnit2
open Semestral.Lexer
open Semestral.Token

let get_list_of_chars s = List.init (String.length s) (String.get s)

let test_tokenize _ =
  let input = "program arrayMax;" |> get_list_of_chars in
  let tokens = lexer input in
  assert_equal 3 (List.length tokens);
  assert_equal 
    [Keyword("program"); Identifier("arrayMax"); Semicolon] 
    tokens

let test_tokenize_list _ =
  let input = "var X : array [-10 .. 20] of integer;" |> get_list_of_chars in
  let tokens = lexer input in
  assert_equal 
    ~printer:(fun l -> "[" ^ String.concat "; " (List.map token_to_string l) ^ "]")
    [Keyword("var"); Identifier("X"); Colon; Keyword("array");
     BraceOpen; Value(IntValue (-10)); DoubleDot; Value(IntValue 20); BraceClose; 
     Keyword("of"); Keyword("integer"); Semicolon] 
    tokens

let test_add_equal _ =
  let input = "X += 1" |> get_list_of_chars in
  let tokens = lexer input in
  assert_equal 
    ~printer:(fun l -> "[" ^ String.concat "; " (List.map token_to_string l) ^ "]")
    [Identifier("X");Assign; Identifier("X"); BinaryOperator(Add); Value(IntValue 1)]
    tokens
    
let test_tokenize_block _ =
  let input = "begin\nreadln(n);\nwriteln(n);\nend." |> get_list_of_chars in
  let tokens = lexer input in
  assert_equal 
    ~printer:(fun l -> "[" ^ String.concat "; " (List.map token_to_string l) ^ "]")
    [Keyword("begin"); Keyword("readln"); ParenOpen; Identifier("n"); ParenClose; Semicolon; 
     Keyword("writeln"); ParenOpen; Identifier("n"); ParenClose; Semicolon; 
     Keyword("end"); Dot] 
    tokens

let test_tokenize_unary_minus _ =
  let input = "X := -X" |> get_list_of_chars in
  let tokens = lexer input in
  assert_equal 
    ~printer:(fun l -> "[" ^ String.concat "; " (List.map token_to_string l) ^ "]")
    [Identifier("X"); Assign; UnaryOperator Minus; Identifier("X")] 
    tokens


  let test_tokenize_hex_num _ =
    let input = "X := $AF" |> get_list_of_chars in
    let tokens = lexer input in
    assert_equal 
      ~printer:(fun l -> "[" ^ String.concat "; " (List.map token_to_string l) ^ "]")
      [Identifier("X"); Assign;  Value( IntValue (175))] 
      tokens

  let test_tokenize_oct_num _ =
    let input = "X := &162" |> get_list_of_chars in
    let tokens = lexer input in
    assert_equal 
      ~printer:(fun l -> "[" ^ String.concat "; " (List.map token_to_string l) ^ "]")
      [Identifier("X"); Assign;  Value( IntValue (114))] 
      tokens
let () =
  run_test_tt_main (
    "lexer tests" >:::
    ["tokenize basic" >:: test_tokenize;
     "tokenize list" >:: test_tokenize_list;
     "tokenize add equal" >:: test_add_equal;
     "tokenize block" >:: test_tokenize_block;
     "tokenize unary minus" >:: test_tokenize_unary_minus;
     "tokenize hex number" >:: test_tokenize_hex_num;
     "tokenize octal number" >:: test_tokenize_oct_num
     ]
  )
