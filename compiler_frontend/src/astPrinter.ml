open Printf
open Ast

module AstPrinter = struct
  let indent n = String.make (n * 2) ' '
  let rec print_expr indent_level = function
    | ExprNode.Value v -> print_val indent_level v
    | Variable v -> print_var indent_level v
    | BinOp b ->
        printf "%sBinOp(%s):\n" (indent (indent_level + 1)) (string_of_binaryOperator b.BinaryOpNode.operator);
        print_expr (indent_level + 1) b.lhs_operand;
        print_expr (indent_level + 1) b.rhs_operand
    | FunctionCall fc ->
        printf "%sFunctionCall(%s):\n" (indent 0) fc.FunctionCallNode.name;
        List.iter (print_expr (indent_level + 1)) fc.params
    | UnaryOp u ->  
      printf "%sUnOp(-):\n" (indent (indent_level + 1));
      print_expr indent_level u;


  and print_var indent_level = function
    | VarNode.Variable (name, is_const, dtype) ->
        printf "%sVariable(name=%s, const=%b, dtype=%s)\n" (indent indent_level) name is_const (ValNode.get_type dtype)
    | VarNode.ArraySubscript arr ->
        printf "%sArraySubscript: %s" (indent indent_level) (arr.array_name);
        printf "Index: ";
        print_expr (indent_level + 1) arr.index;

  and string_of_binaryOperator = function
    | Add -> "+"
    | Subtract -> "-"
    | Multiply -> "*"
    | Divide -> "div"
    | EqualTo -> "="
    | NotEqualTo -> "<>"
    | LessThan -> "<"
    | LessThanOrEqualTo -> "<="
    | GreaterThan -> ">"
    | GreaterThanOrEqualTo -> ">="
    | And -> "and"
    | Or -> "or"
    | Modulo -> "mod"


  and print_val indent_level = function
    | ValNode.Val (IntValue i) -> printf "%sIntValue(%d)\n" (indent indent_level) i
    | ValNode.Val (FloatValue f) -> printf "%sFloatValue(%f)\n" (indent indent_level) f
    | ValNode.Val (StringValue s) -> printf "%sStringValue(\"%s\")\n" (indent indent_level) s
    | ValNode.Val None -> printf "%sNone\n" (indent indent_level)
    | ValNode.Array arr ->
        printf "%sArray(start=%d, end=%d, dtype=%s)\n"
          (indent indent_level) arr.start arr.end_ arr.dtype
    | _ -> printf "Unknown value type"

  and print_statement indent_level = function
    | StatementNode.Assign a ->
        printf "%sAssign:\n" (indent indent_level);
        printf "%sLHS: " (indent (indent_level + 1));
        print_var 0 a.lhs;
        printf "%sRHS: " (indent (indent_level + 1));
        print_expr 0 a.rhs
    | ProcedureCall pc ->
        printf "%sProcedureCall(%s):\n" (indent indent_level) pc.name;
        List.iter (print_expr (indent_level + 1)) pc.params
    | IfElse ie ->
        printf "%sIf:\n" (indent indent_level);
        print_expr (indent_level + 1) ie.condition;
        printf "%sThen:\n" (indent indent_level);
        print_statement (indent_level + 1) ie.then_branch;
        (match ie.else_branch with
         | Some else_ ->
             printf "%sElse:\n" (indent indent_level);
             print_statement (indent_level + 1) else_
         | None -> ())
    | While w ->
        printf "%sWhile:\n" (indent indent_level);
        print_expr (indent_level + 1) w.condition;
        print_statement (indent_level + 1) w.body
    | For f ->
        printf "%sFor %s from:\n" (indent indent_level) f.loop_var;
        print_expr (indent_level + 1) f.start;
        printf "%sto\n" (indent indent_level);
        print_expr (indent_level + 1) f.finish;
        print_statement (indent_level + 1) f.body
    | Read r ->
        printf "%sRead" (indent indent_level);
        print_expr (indent_level) r.var_name
    | Write w ->
      printf "%sWrite" (indent indent_level);
      print_expr (indent_level) w.output
    | Block b ->
        printf "%sBlock:\n" (indent indent_level);
        List.iter (fun v -> printf "%s" (indent (indent_level + 1)); 
                          print_var (indent_level + 1) v) b.variables;    
        List.iter (print_statement (indent_level + 1)) b.statements
    | Exit -> printf "%sExit\n" (indent indent_level)

  let print_function_def indent_level f =
    printf "%sFunction %s(%s): %s\n"
      (indent indent_level)
      f.FunctionDefNode.name
      (String.concat ", " (List.map (fun p -> p.ParamNode.name ^ ": " ^ p.dtype) f.params))
      f.return_type;
    if not f.is_forward then
      Option.iter (print_statement (indent_level + 1)) f.body

  let print_procedure_def indent_level p =
    printf "%sProcedure %s(%s)\n"
      (indent indent_level)
      p.ProcedureDefNode.name
      (String.concat ", " (List.map (fun p -> p.ParamNode.name ^ ": " ^ p.dtype) p.params));
    if not p.is_forward then
      Option.iter (print_statement (indent_level + 1)) p.body

  let print_program program =
    printf "Program %s\n" program.ProgramNode.program_name;
    List.iter (fun v -> print_var 1 v) program.variables;
    List.iter (print_procedure_def 1) program.procedures_def;
    List.iter (print_function_def 1) program.functions_def;
    printf "Main Block:\n";
    print_statement 0 program.mainblock

end
