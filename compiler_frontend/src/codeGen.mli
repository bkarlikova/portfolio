module L = Llvm
exception CodeGenError of string
type code_gen_env = {
  the_module : L.llmodule;
  builder : L.llbuilder;
  variables : (string, L.llvalue * L.lltype) Hashtbl.t;
  arrays : (string, Ast.ArrayNode.t) Hashtbl.t;
  functions : (string, L.llvalue * L.lltype) Hashtbl.t;
  procedures : (string, L.llvalue * L.lltype) Hashtbl.t;
  mutable exit_target : L.llbasicblock option;
}
module CodeGen :
  sig
    val context : L.llcontext
    val void_t : L.lltype
    val int32_t : L.lltype
    val int8_t : L.lltype
    val string_t : L.lltype
    val val_t : L.lltype
    val float_t : L.lltype
    val copy_env : code_gen_env -> code_gen_env
    val copy_env_w_new_builder : code_gen_env -> L.llbuilder -> code_gen_env
    val string_to_lltype : string -> L.lltype
    val get_param_type : Ast.ParamNode.t -> L.lltype
    val get_expr_type : Ast.ExprNode.t -> L.lltype
    val unify_cond_val : L.llbuilder -> L.llvalue -> L.llvalue
    val get_element_on_index :
      code_gen_env -> L.llvalue -> L.llvalue -> string -> L.llvalue
    val is_terminated : L.llbuilder -> bool
    val code_gen_alloc_variable :
      code_gen_env -> Ast.VarNode.t -> code_gen_env
    val code_gen_get_existing_variable :
      code_gen_env -> Ast.VarNode.t -> bool -> L.llvalue
    val code_gen_expr : code_gen_env -> Ast.ExprNode.t -> L.llvalue
    val code_gen_binop : code_gen_env -> Ast.BinaryOpNode.t -> L.llvalue
    val code_gen_stmt_list :
      code_gen_env -> Ast.StatementNode.t list -> code_gen_env
    val code_gen_block : code_gen_env -> Ast.BlockNode.t -> code_gen_env
    val code_gen_stmt : code_gen_env -> Ast.StatementNode.t -> code_gen_env
    val code_gen_function :
      code_gen_env -> Ast.FunctionDefNode.t -> code_gen_env
    val code_gen_func_call :
      code_gen_env -> Ast.FunctionCallNode.t -> L.llvalue
    val code_gen_procedure :
      code_gen_env -> Ast.ProcedureDefNode.t -> code_gen_env
    val code_gen_proc_call :
      code_gen_env -> Ast.ProcedureCallNode.t -> code_gen_env
    val code_gen_if_else : code_gen_env -> Ast.IfElseNode.t -> code_gen_env
    val code_gen_for_loop : code_gen_env -> Ast.ForNode.t -> code_gen_env
    val code_gen_while : code_gen_env -> Ast.WhileNode.t -> code_gen_env
    val code_gen_read : code_gen_env -> Ast.ReadNode.t -> code_gen_env
    val code_gen_write : code_gen_env -> Ast.WriteNode.t -> code_gen_env
    val code_gen_assign : code_gen_env -> Ast.AssignNode.t -> code_gen_env
    val code_gen_exit : code_gen_env -> code_gen_env
    val code_gen_module : Ast.ProgramNode.t -> L.llmodule
    val code_gen_program : Ast.ProgramNode.t -> unit
  end
