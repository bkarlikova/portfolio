module AstPrinter :
  sig
    val indent : int -> string
    val print_expr : int -> Ast.ExprNode.t -> unit
    val print_var : int -> Ast.VarNode.t -> unit
    val string_of_binaryOperator : Token.binaryOperator -> string
    val print_val : int -> Ast.ValNode.t -> unit
    val print_statement : int -> Ast.StatementNode.t -> unit
    val print_function_def : int -> Ast.FunctionDefNode.t -> unit
    val print_procedure_def : int -> Ast.ProcedureDefNode.t -> unit
    val print_program : Ast.ProgramNode.t -> unit
  end
