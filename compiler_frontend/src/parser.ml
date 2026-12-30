open Ast
open Lexer
open Token

exception ParserError of string
exception ArraySizeError of string


let parse_value input = 
  match input with
  | IntValue i -> ValNode.Val (IntValue i)
  | FloatValue f -> ValNode.Val (FloatValue f)
  | StringValue s -> ValNode.Val (StringValue s)
  | None -> ValNode.Val None
  | _ -> raise (ParserError ("Invalid value type got: " ^ (token_to_string (Value input))))


let parse_list_of_variables input = 
  let rec helper acc rest =
    match rest with
    | Identifier i :: Colon :: tail -> List.rev (i :: acc), tail
    | Identifier i :: Comma :: tail -> helper (i :: acc) tail
    | _ -> raise (ParserError ("Invalid variable declaration, got: " ^ (token_to_string (List.hd rest))))
  in
  helper [] input

let parse_type input =
  match input with
  | Keyword "integer" -> ValNode.Val (IntValue 0)
  | Keyword "float" -> ValNode.Val (FloatValue 0.0)
  | _ -> raise (ParserError ("Unknown type got: " ^ (token_to_string input)))



let parse_constants input = 
  let rec helper acc rest = 
  match rest with
  | Semicolon :: tail -> helper acc tail
  | Identifier i :: BinaryOperator EqualTo :: Value v :: tail ->
      let value = parse_value (v) in
      let const_node = VarNode.Variable (i, true, value) in
      helper (const_node :: acc) tail
  | _ -> List.rev acc, rest
  in
  helper [] input

let parse_var_type input = 
  match input with
  | Keyword "array" :: BraceOpen :: Value IntValue i:: DoubleDot :: Value IntValue j :: BraceClose :: Keyword "of" ::  Keyword dtype :: Semicolon :: tail -> 
    if i > j then
      raise (ArraySizeError ("Invalid array declaration, start index " ^ string_of_int i ^ " is greater than end index " ^ string_of_int j));
    ValNode.Array (ArrayNode.create i j dtype), tail
  | Keyword dtype :: Semicolon :: tail ->
     parse_type (Keyword dtype), tail
  | _ -> raise (ParserError ("Expected type declaration after variable names, got: " ^ (token_to_string (List.hd input))))


let parse_variable (input: token list) =
  let rec helper acc rest =
    match rest with
    | Identifier id :: Colon :: Keyword dtype :: tail ->
      let dtype, rest' = parse_var_type (Keyword dtype :: tail) in
      helper (VarNode.Variable (id, false, dtype) :: acc) rest'
    | Identifier _ :: Comma :: _ -> 
      let names, rest' = parse_list_of_variables rest in
      let dtype, rest'' = parse_var_type rest' in
      ((List.map (fun name -> VarNode.Variable (name, false, dtype)) names), rest'')
    | _ -> acc, rest
    in
  helper [] input


let parse_all_variables input =
  
  let rec helper acc rest =
    match rest with
    | Keyword "var" :: tail ->
        let vars, rest' = parse_variable tail in
        helper (vars @ acc) rest'
    | Keyword "const" :: tail ->
        let consts, rest' = parse_constants tail in
        helper (consts @ acc) rest'
    | _ -> List.rev acc, rest
  in
  helper [] input

let rec parse_expression input =
  let lhs, rest = parse_expr_L4 input in
  parse_expr_L5_tail lhs rest

and parse_expr_L5_tail lhs input =
  match input with
  | BinaryOperator Or :: rest ->
      let rhs, rest' = parse_expr_L4 rest in
      let node = ExprNode.BinOp (BinaryOpNode.create Or lhs rhs) in
      parse_expr_L5_tail node rest'
  | _ -> (lhs, input)

and parse_expr_L4 input =
  let lhs, rest = parse_expr_L3 input in
  parse_expr_L4_tail lhs rest

and parse_expr_L4_tail lhs input =
  match input with
  | BinaryOperator And :: rest ->
      let rhs, rest' = parse_expr_L3 rest in
      let node = ExprNode.BinOp (BinaryOpNode.create And lhs rhs)in
      parse_expr_L4_tail node rest'
  | _ -> (lhs, input)

and parse_expr_L3 input =
  let lhs, rest = parse_expr_L2 input in
  parse_expr_L3_tail lhs rest

and parse_expr_L3_tail lhs input =
  match input with
  | BinaryOperator op :: rest when op = EqualTo || op = NotEqualTo || op = LessThan || op = GreaterThan || op = LessThanOrEqualTo || op = GreaterThanOrEqualTo ->
      let rhs, rest' = parse_expr_L2 rest in
      let node = ExprNode.BinOp (BinaryOpNode.create op lhs rhs) in
      parse_expr_L3_tail node rest'
  | _ -> (lhs, input)

and parse_expr_L2 input =
  let lhs, rest = parse_expr_L1 input in
  parse_expr_L2_tail lhs rest

and parse_expr_L2_tail lhs input =
  match input with
  | BinaryOperator op :: rest when op = Add || op = Subtract ->
      let rhs, rest' = parse_expr_L1 rest in
      let node = BinaryOpNode.create op lhs rhs in
      let simplified_node = BinaryOpNode.simplify node in
      parse_expr_L2_tail simplified_node rest'
  | _ -> (lhs, input)  

and parse_expr_L1 input =
  let lhs, rest = parse_expr_L0 input in
  parse_expr_L1_tail lhs rest

and parse_expr_L1_tail lhs input =
  match input with
  | BinaryOperator op :: rest when op = Multiply || op = Divide || op = Modulo ->
      let rhs, rest' = parse_expr_L0 rest in
      let node = BinaryOpNode.create op lhs rhs in
      let simplified_node = BinaryOpNode.simplify node in
      parse_expr_L1_tail simplified_node rest'
  | _ -> (lhs, input)  

and parse_expr_L0 input =
  match input with
  | ParenOpen :: tail -> 
      let expr, rest = parse_expression tail in
      begin match rest with
      | ParenClose :: rest' -> (expr, rest')
      | _ -> raise (ParserError "Expected closing parenthesis")
      end
  | Value v :: tail ->
      let value_node = parse_value v in
      (Value value_node, tail)
  | Identifier id :: ParenOpen :: tail ->
      let args, rest = parse_arguments tail in
      ExprNode.FunctionCall (FunctionCallNode.create id args), rest
  | Identifier id :: BraceOpen :: tail ->
      let idx, rest = parse_expression tail in
      begin
      match rest with
      | BraceClose :: rest' -> (ExprNode.Variable (VarNode.ArraySubscript (ArraySubscriptNode.create id idx)), rest')
      | _ -> raise (ParserError ("Incomplete subscript, got " ^ (token_to_string (List.hd rest))))
      end
  | Identifier id :: tail -> ExprNode.Variable (VarNode.Variable (id, false, (ValNode.Val None))), tail
  | UnaryOperator Minus :: tail ->
        let expr, rest = parse_expression tail in  
        (ExprNode.UnaryOp expr, rest)
  | _ -> raise (ParserError ("Invalid expression, got: " ^ (token_to_string (List.hd input))))


and parse_arguments input = 
  let rec helper acc rest = 
    let arg, rest' = parse_expression rest in
    match rest' with
    | ParenClose :: tail -> (List.rev (arg :: acc), tail)
    | Comma :: tail -> helper (arg :: acc) tail
    | _ -> raise (ParserError ("Invalid function call arguments, got: " ^ (token_to_string (List.hd rest'))))
  in
  helper [] input

let parse_writeln input =
  let arg, rest = parse_expression input in
  match rest with
  | ParenClose :: rest' -> StatementNode.Write (WriteNode.create arg), rest'
  | _ -> raise (ParserError ("Missing closing parenthesis, got:" ^ (token_to_string (List.hd rest))))

 

let parse_readln input =
  let arg, rest = parse_expression input in
  match rest with
  | ParenClose :: rest' ->   StatementNode.Read (ReadNode.create arg), rest'
  | _ -> raise (ParserError ("Missing closing parenthesis, got:" ^ (token_to_string (List.hd rest))))

let rec parse_statement input = 
  match input with
  | Identifier i :: Assign :: tail -> parse_assignment (Assign :: tail) i
  | Identifier i :: BraceOpen :: tail -> parse_assignment (BraceOpen :: tail)  i
  | Identifier i :: ParenOpen :: tail -> parse_procedure_call tail i
  | Keyword "if" :: tail -> parse_if_statement tail
  | Keyword "while" :: tail -> parse_while_statement tail
  | Keyword "for" :: tail -> parse_for_statement tail
  | Keyword "begin" :: _ -> parse_block input
  | Keyword "var" :: _ -> parse_block input
  | Keyword "const" :: _ -> parse_block input
  | Keyword "writeln" :: ParenOpen :: tail -> parse_writeln tail
  | Keyword "readln" :: ParenOpen :: tail -> parse_readln tail
  | Keyword "exit" :: tail -> StatementNode.Exit, tail
  | Semicolon :: tail -> parse_statement tail
  | _ -> raise (ParserError ("Invalid statement, got: " ^ (token_to_string (List.hd input))))

and parse_statements input =
  let rec helper acc rest =
    let stmt, rest' = parse_statement rest in
    match rest' with
    | Semicolon :: Keyword "end" :: tail -> List.rev (stmt :: acc), (Keyword "end" :: tail)
    | Keyword "end" :: _ -> List.rev (stmt :: acc), ( rest')
    | Semicolon :: tail ->  helper (stmt :: acc) tail
    | _ -> List.rev (stmt :: acc), rest'
  in
  helper [] input

and parse_block input =
  let vars, rest = parse_all_variables input in 
  match rest with
  | Keyword "begin" :: tail ->
      let statements, rest = parse_statements tail in
      begin match rest with
      | Keyword "end" :: tail' -> StatementNode.Block (BlockNode.create vars statements), tail'
      | _ -> raise (ParserError ("Expected 'end' after block, or haven't you forgot a semicolon? Got: " ^ (token_to_string (List.hd rest))))
      end
  | _ -> 
    let statement, rest = parse_statement rest in
    StatementNode.Block (BlockNode.create [] [statement]), rest
and parse_assignment input i = 
  match input with
  | BraceOpen :: tail ->
    let idx, rest = parse_expression tail in
    begin match rest with
      | BraceClose :: Assign :: rest' -> 
        let expr, rest'' = parse_expression rest' in
        let var = VarNode.ArraySubscript (ArraySubscriptNode.create i idx) in
        StatementNode.Assign (AssignNode.create var expr), rest''
      | _ -> raise (ParserError ("Incomplete subscript, got " ^ (token_to_string (List.hd rest))))
    end
  | Assign :: tail -> 
    let var = VarNode.Variable (i, false, ValNode.Val None) in
    let expr, rest = parse_expression tail in
    StatementNode.Assign (AssignNode.create var expr), rest
  | _ -> raise (ParserError ("Expected ':=' in assignment, got " ^ (token_to_string (List.hd input))))

and parse_procedure_call input i =
  let args, rest = parse_arguments input in
  if i = "dec" then
    match List.hd args with 
    | ExprNode.Variable var -> 
        let rhs = ExprNode.BinOp (BinaryOpNode.create Subtract 
                                  (List.hd args) 
                                  (ExprNode.Value (ValNode.Val (IntValue 1)))) in
        StatementNode.Assign (AssignNode.create var rhs), rest
    | _ -> raise (ParserError ("invalid type for dec"))
  else
    (StatementNode.ProcedureCall (ProcedureCallNode.create i args)), rest


and parse_if_statement input =
  let cond, rest = parse_expression input in
  match rest with
  | Keyword "then" :: tail ->
      let then_block, rest' = parse_block tail in
      begin
        match rest' with
        | Keyword "else" :: tail' -> 
          let else_block, rest'' = parse_block tail' in
          StatementNode.IfElse (IfElseNode.create cond then_block (Some else_block)), rest''
        | _ -> StatementNode.IfElse (IfElseNode.create cond then_block None), rest'
      end
  | _ -> raise (ParserError ("Expected 'then' after if condition, got: " ^ (token_to_string (List.hd rest))))

and parse_while_statement input =
  let cond, rest = parse_expression input in
  match rest with
  | Keyword "do" :: tail ->
      let body, rest' = parse_block tail in
      StatementNode.While (WhileNode.create cond body), rest'
  | _ -> raise (ParserError ("Expected 'do' after while condition, got: " ^ (token_to_string (List.hd rest))))

and parse_for_statement input =
  match input with
  | Identifier i :: Assign :: start :: Keyword up_down :: tail ->
      let start_value, _ = parse_expression [start] in
      let end_value, rest = parse_expression tail in
      let rest' = 
        (match rest with
        | Keyword "do" :: tail ->  tail
        | _ -> raise (ParserError "Missinng keyword 'do'")
        ) in
      let body, rest'' = parse_block rest' in
      begin
      match up_down with
      | "to" -> StatementNode.For (ForNode.create i start_value end_value 1 body), rest''
      | "downto" -> StatementNode.For (ForNode.create i start_value end_value (-1) body), rest''
      | _ ->
        raise (ParserError ("Invalid for loop direction: " ^ up_down))
      end
  | _ -> raise (ParserError ("Invalid for statement, got: " ^ (token_to_string (List.hd input))))
  

let parse_params input =
  let rec helper acc rest =
    match rest with
    | Identifier i :: Colon :: Keyword dtype :: Semicolon :: tail ->
        let param = ParamNode.create i dtype in
        helper (param :: acc) tail
    | Identifier i :: Colon :: Keyword dtype :: ParenClose :: tail ->
        let param = ParamNode.create i dtype  in
        List.rev (param :: acc), tail
    | _ -> raise (ParserError ("Invalid function parameters, got: " ^ (token_to_string (List.hd rest))))
  in
  helper [] input


let parse_function_definition input =
  match input with
  | Keyword "function" :: Identifier name :: ParenOpen :: tail ->
      let params, rest = parse_params tail in
      begin match rest with
      | Colon :: Keyword return_type :: Semicolon :: Keyword "forward" :: Semicolon :: tail ->
        FunctionDefNode.create name params return_type None true, tail
      | Colon :: Keyword return_type :: Semicolon :: tail ->
        let body, rest' = parse_block tail in
        FunctionDefNode.create name params return_type (Some body) false, rest'
      | _ -> raise (ParserError ("Expected 'return' after function parameters, got: " ^ (token_to_string (List.hd rest))))
      end
  | _ -> raise (ParserError ("Invalid function definition, got: " ^ (token_to_string (List.hd input))))

let parse_procedure_definition input =
  match input with
  | Keyword "procedure" :: Identifier name :: ParenOpen :: tail ->
      let params, rest = parse_params tail in
      begin match rest with
      | Colon ::  Keyword "forward" :: Semicolon :: tail ->
        ProcedureDefNode.create name params None true, tail
      | Semicolon :: tail ->
        let body, rest' = parse_block tail in
        ProcedureDefNode.create name params (Some body)false, rest'
      | _ -> raise (ParserError ("Expected 'return' after function parameters, got: " ^ (token_to_string (List.hd rest))))
      end
  | _ -> raise (ParserError ("Invalid function definition, got: " ^ (token_to_string (List.hd input))))


let parse_program input = 
  match input with
  | Keyword "program" :: Identifier name :: Semicolon :: tail ->
      let rec helper accF accP accV rest =
        match rest with
        | Keyword "function" :: _ ->
            let func_def, rest' = parse_function_definition rest in
            helper (func_def :: accF) accP accV rest'
        | Keyword "procedure" :: _ ->
            let proc_def, rest' = parse_procedure_definition rest in
            helper accF (proc_def :: accP) accV rest'
        | Keyword "var" :: _ | Keyword "const" :: _ ->
            let vars, rest' = parse_all_variables rest in
            helper accF accP (vars @ accV) rest'
        | Keyword "begin" :: _ -> 
            let block, rest' = parse_block rest in
            begin
              match rest' with
              | Dot :: [] -> (List.rev accF, List.rev accP, accV, block)
              | _ -> raise (ParserError ("Expected '.' at the end of the program, got: " ^ (token_to_string (List.hd rest'))))
            end
        | Semicolon :: tail -> helper accF accP accV tail
        | _ -> raise (ParserError ("Invalid program structure, probably missing 'begin' got: " ^ (token_to_string (List.hd rest))))
      in
      let functions_def, procedures_def, variables, main_block = helper [] [] [] tail in
      ProgramNode.create name variables procedures_def functions_def main_block
  | _ -> raise (ParserError ("Invalid program definition, missing program and its name, got: " ^ (token_to_string (List.hd input))))