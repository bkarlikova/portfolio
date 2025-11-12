exception ParserError of string
exception ArraySizeError of string
val parse_value : Token.value -> Ast.ValNode.t
val parse_list_of_variables :
  Token.token list -> string list * Token.token list
val parse_type : Token.token -> Ast.ValNode.t
val parse_constants :
  Token.token list -> Ast.VarNode.t list * Token.token list
val parse_var_type : Token.token list -> Ast.ValNode.t * Token.token list
val parse_variable :
  Token.token list -> Ast.VarNode.t list * Token.token list
val parse_all_variables :
  Token.token list -> Ast.VarNode.t list * Token.token list
val parse_expression : Token.token list -> Ast.ExprNode.t * Token.token list
val parse_expr_L5_tail :
  Ast.ExprNode.t -> Token.token list -> Ast.ExprNode.t * Token.token list
val parse_expr_L4 : Token.token list -> Ast.ExprNode.t * Token.token list
val parse_expr_L4_tail :
  Ast.ExprNode.t -> Token.token list -> Ast.ExprNode.t * Token.token list
val parse_expr_L3 : Token.token list -> Ast.ExprNode.t * Token.token list
val parse_expr_L3_tail :
  Ast.ExprNode.t -> Token.token list -> Ast.ExprNode.t * Token.token list
val parse_expr_L2 : Token.token list -> Ast.ExprNode.t * Token.token list
val parse_expr_L2_tail :
  Ast.ExprNode.t -> Token.token list -> Ast.ExprNode.t * Token.token list
val parse_expr_L1 : Token.token list -> Ast.ExprNode.t * Token.token list
val parse_expr_L1_tail :
  Ast.ExprNode.t -> Token.token list -> Ast.ExprNode.t * Token.token list
val parse_expr_L0 : Token.token list -> Ast.ExprNode.t * Token.token list
val parse_arguments :
  Token.token list -> Ast.ExprNode.t list * Token.token list
val parse_writeln :
  Token.token list -> Ast.StatementNode.t * Token.token list
val parse_readln : Token.token list -> Ast.StatementNode.t * Token.token list
val parse_statement :
  Token.token list -> Ast.StatementNode.t * Token.token list
val parse_statements :
  Token.token list -> Ast.StatementNode.t list * Token.token list
val parse_block : Token.token list -> Ast.StatementNode.t * Token.token list
val parse_assignment :
  Token.token list -> string -> Ast.StatementNode.t * Token.token list
val parse_procedure_call :
  Token.token list -> string -> Ast.StatementNode.t * Token.token list
val parse_if_statement :
  Token.token list -> Ast.StatementNode.t * Token.token list
val parse_while_statement :
  Token.token list -> Ast.StatementNode.t * Token.token list
val parse_for_statement :
  Token.token list -> Ast.StatementNode.t * Token.token list
val parse_params :
  Token.token list -> Ast.ParamNode.t list * Token.token list
val parse_function_definition :
  Token.token list -> Ast.FunctionDefNode.t * Token.token list
val parse_procedure_definition :
  Token.token list -> Ast.ProcedureDefNode.t * Token.token list
val parse_program : Token.token list -> Ast.ProgramNode.t
