open OUnit2
open Semestral.Parser
open Semestral.Lexer
open Semestral.Ast


let test_parse_variable _ =
  let input = "var Z : integer;" |> get_list_of_chars in
  let tokens = lexer input in
  let result, _ = parse_all_variables tokens in
  assert_equal 
    [VarNode.Variable ("Z", false, (ValNode.Val (IntValue 0)))] 
    result

let test_parse_variables _ =
  let input = "var Z : integer; var X : integer;" |> get_list_of_chars in
  let tokens = lexer input in
  let result, _ = parse_all_variables tokens in
  assert_equal 
    [VarNode.Variable ("Z", false, (ValNode.Val (IntValue 0))); VarNode.Variable ("X", false, (ValNode.Val (IntValue 0)))] 
    result

let test_parse_array_variable _ =
  let input = "var A : array [0 .. 10] of integer;" |> get_list_of_chars in
  let tokens = lexer input in
  let result, _ = parse_all_variables tokens in
  assert_equal 
    [VarNode.Variable ("A", false, (ValNode.Array (ArrayNode.create 0 10 "integer")))] 
    result

let test_parse_array_variable_neg_index _ =
  let input = "var A : array [-3 .. 10] of integer;" |> get_list_of_chars in
  let tokens = lexer input in
  let result, _ = parse_all_variables tokens in
  assert_equal 
    [VarNode.Variable ("A", false, (ValNode.Array (ArrayNode.create (-3) 10 "integer")))] 
    result

let test_parse_constant_variable _ =
  let input = "const PI = 3.14;" |> get_list_of_chars in
  let tokens = lexer input in
  let result, _ = parse_all_variables tokens in
  assert_equal 
    [VarNode.Variable ("PI", true, (ValNode.Val (FloatValue 3.14)))] 
    result

let test_parse_expr_w_func_call _ =
  let input = "n * func(1-n);" |> get_list_of_chars in
  let tokens = lexer input in
  let result, _ = parse_expression tokens in
  assert_equal 
    (ExprNode.BinOp (BinaryOpNode.create Multiply 
      (ExprNode.Variable (VarNode.Variable ("n", false, (ValNode.Val (None))))) 
      (ExprNode.FunctionCall (FunctionCallNode.create "func" [ExprNode.BinOp (BinaryOpNode.create Subtract 
        (ExprNode.Value (ValNode.Val (IntValue 1))) 
        (ExprNode.Variable (VarNode.Variable ("n", false, (ValNode.Val (None))))))]))))
    result

    
let test_parse_expression str expected = 
  let input = str |> get_list_of_chars in
  let tokens = lexer input in
  let result, _ = parse_expression tokens in
  assert_equal 
    expected
    result

let test_parse_program str expected =
  let input = str |> get_list_of_chars in
  let tokens = lexer input in
  let result = parse_program tokens in
  (*AstPrinter.print_program result;*)
  assert_equal 
    expected
    result


let () =
  run_test_tt_main (
    "parser tests" >:::
    ["parse variable" >:: test_parse_variable;
    "parse multiple variables" >:: test_parse_variables;
     "parse array variable" >:: test_parse_array_variable;
     "parse array variable with negative index" >:: test_parse_array_variable_neg_index;
     "parse constant variable" >:: test_parse_constant_variable;
     "parse arithmetic expression" >:: (fun _ -> test_parse_expression "3 + 1 * (4)" (ExprNode.Value (ValNode.Val (IntValue 7))));
     "parse arithmetic expression with float" >:: (fun _ -> test_parse_expression "3.5 + 1.5 = 1" (ExprNode.BinOp (BinaryOpNode.create EqualTo (ExprNode.Value (ValNode.Val (FloatValue 5.0))) (ExprNode.Value (ValNode.Val (IntValue 1))))));
     "parse arithmetic expression with mixed types" >:: (fun _ -> test_parse_expression "3 + 1.5" (ExprNode.Value (ValNode.Val (FloatValue 4.5))));
     "parse program" >:: 
     (fun _ -> test_parse_program "program test; var X : integer; const Y = 30; begin X := 2; end."
     (ProgramNode.create 
      "test"
      [VarNode.Variable ("X", false, (ValNode.Val (IntValue 0)));
       VarNode.Variable ("Y", true, (ValNode.Val (IntValue 30)))] 
       [] 
       [] 
       (StatementNode.Block (BlockNode.create 
                            [] 
                            [ (StatementNode.Assign (AssignNode.create
                                (VarNode.Variable ("X", false, (ValNode.Val (None)))) 
                                (ExprNode.Value (ValNode.Val (IntValue 2)))))
                            ]
                            ))));
    "unary minus applies only to its operand" >:: (fun _ ->
      let x = ExprNode.Variable (VarNode.Variable ("x", false, ValNode.Val None)) in
      test_parse_expression "-x + 5"
        (ExprNode.BinOp (BinaryOpNode.create Add
          (ExprNode.UnaryOp x)
          (ExprNode.Value (ValNode.Val (IntValue 5))))));
    "parse function call" >:: test_parse_expr_w_func_call;
    ]
  )
