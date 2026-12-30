open Ast
open Token

module StringMap = Map.Make(String)
module L = Llvm
exception CodeGenError of string

type code_gen_env = {
  the_module : L.llmodule;
  builder : L.llbuilder;
  variables : (string, (L.llvalue*L.lltype)) Hashtbl.t;
  arrays : (string, ArrayNode.t) Hashtbl.t;
  functions : (string, (L.llvalue*L.lltype)) Hashtbl.t;
  procedures : (string,(L.llvalue*L.lltype)) Hashtbl.t;
  mutable exit_target : L.llbasicblock option;
}


module CodeGen = struct 
  let context = L.global_context () 
  let void_t = L.void_type context 
  let int32_t = L.i32_type context
  let int8_t = L.i8_type context 
  let string_t = L.pointer_type context 
  let val_t = L.pointer_type context
  let float_t = L.float_type context 

  let copy_env (env: code_gen_env) =
    {
      the_module = env.the_module;
      builder = env.builder;
      variables = Hashtbl.copy env.variables;
      arrays = Hashtbl.copy env.arrays;
      functions = Hashtbl.copy env.functions;
      procedures = Hashtbl.copy env.procedures;
      exit_target = env.exit_target;
    }

  let copy_env_w_new_builder (env: code_gen_env) (builder: L.llbuilder)=
    {
      the_module = env.the_module;
      builder = builder;
      variables = Hashtbl.copy env.variables;
      arrays = Hashtbl.copy env.arrays;
      functions = Hashtbl.copy env.functions;
      procedures = Hashtbl.copy env.procedures;
      exit_target = env.exit_target;
    }


  let string_to_lltype (str: string) : L.lltype = 
    match str with
    | "integer" -> int32_t
    | "float" -> float_t
    | "string" -> string_t
    | "array_sub" -> void_t
    | _ -> raise (CodeGenError ("Invalid dtype: " ^ str))

  let get_param_type (var : ParamNode.t) = 
    string_to_lltype var.dtype

  let get_expr_type (expr: ExprNode.t) =
    string_to_lltype (ExprNode.get_type expr) 

  let unify_cond_val (builder: L.llbuilder) (cond_val: L.llvalue) =
    let ty = L.type_of cond_val in
    match L.classify_type ty with
    | L.TypeKind.Integer -> 
      let zero = L.const_int ty 0 in
      L.build_icmp L.Icmp.Ne cond_val zero "__boolcast__" builder
    | L.TypeKind.Float ->
      let zero = L.const_float ty 0.0 in
      L.build_fcmp L.Fcmp.One cond_val zero "__boolcast__" builder 
    | _ -> L.const_int (L.i1_type (L.global_context ())) 0 (* return false*)

  let get_element_on_index (env: code_gen_env) (array_ptr: L.llvalue) (index: L.llvalue) (name: string) =
    let array_type = L.type_of array_ptr |> Llvm.element_type  in
    let zero = L.const_int int32_t 0 in
    L.build_in_bounds_gep array_type array_ptr [| zero; index |] name env.builder


  let is_terminated (builder: L.llbuilder) =
    L.block_terminator (L.insertion_block builder) <> None

  let rec code_gen_alloc_variable (env: code_gen_env) (var : VarNode.t) : code_gen_env =
    match var with
    | Variable (name, is_const, v) ->         
      let var_type = get_expr_type (ExprNode.Variable var) in
      begin 
      match v with
        | Val IntValue i -> 
          if is_const then
            let alloca = L.build_alloca var_type name env.builder in
            let const_value = L.const_int int32_t i in 
            L.build_store const_value alloca env.builder |> ignore ;
            Hashtbl.replace env.variables name (alloca, var_type);
            env
          else
            let alloca = L.build_alloca var_type name env.builder in
            Hashtbl.replace env.variables name (alloca, var_type);
            env
        | Val FloatValue f -> 
          if is_const then
            let alloca = L.build_alloca var_type name env.builder in
            let const_value = L.const_float float_t f in 
            L.build_store const_value alloca env.builder |> ignore ;
            Hashtbl.replace env.variables name (alloca, var_type);
            env
          else
            let alloca = L.build_alloca var_type name env.builder in
            Hashtbl.replace env.variables name (alloca, var_type);
            env
        | Array arr ->
          let arr_len = ArrayNode.length arr in
          let arr_ty = L.array_type var_type arr_len in
          let arr_alloca = L.build_alloca arr_ty name env.builder in 
          Hashtbl.replace env.variables name (arr_alloca, arr_ty);
          Hashtbl.replace env.arrays name arr;
          env
        | _ -> raise (CodeGenError "Invalid type of variable")
      end
    | _ -> raise (CodeGenError ("Cannot create this variable"))
  
  and code_gen_get_existing_variable (env: code_gen_env) (var: VarNode.t) (pointer: bool): L.llvalue =
    match var with
    | Variable (name, _, _) ->      
      begin 
        match Hashtbl.find_opt env.variables name with
        | None ->  raise (CodeGenError ("Unknown variable: " ^ name))
        | Some (v, t) -> 
          if pointer then v 
          else L.build_load t v name env.builder
      end
    | ArraySubscript a -> 
          (match Hashtbl.find_opt env.variables a.array_name with
          | None -> raise (CodeGenError ("Unknown array: " ^ a.array_name))
          | Some (arr, arr_type) -> 
            let array_node = Hashtbl.find env.arrays a.array_name in
            (* index offset *)
            let idx_adjusted = 
              let i_val = code_gen_expr env a.index in
              let lb_val = L.const_int int32_t array_node.start in
              L.build_sub i_val lb_val "idx_adj" env.builder
            in
            if (L.type_of idx_adjusted) <> int32_t then
              raise (CodeGenError ("Index must be an integer"));
            let gep = L.build_gep arr_type arr [| L.const_int int32_t 0; idx_adjusted |] "elem_ptr" env.builder in
            if pointer then gep
            else L.build_load (L.element_type arr_type) gep "loaded_elem" env.builder
          )

      
  and code_gen_expr (env: code_gen_env) (expr: ExprNode.t ) : L.llvalue = 
    match expr with
    | Value (ValNode.Val (IntValue i)) -> L.const_int int32_t i
    | Value (ValNode.Val (FloatValue f)) -> L.const_float float_t f
    | Value (ValNode.Val (StringValue s)) -> L.const_stringz context s
    | Variable v -> code_gen_get_existing_variable env v false
    | BinOp bin_op_node -> code_gen_binop env bin_op_node
    | FunctionCall f -> code_gen_func_call env f
    | UnaryOp u -> 
      let expr_val = code_gen_expr env u in
      L.build_neg expr_val "__neg__" env.builder
    | _ -> raise (CodeGenError "Unsupported expression")

  
  and code_gen_binop (env: code_gen_env) (binop: BinaryOpNode.t) =
    let lhs = code_gen_expr env binop.lhs_operand in
    let rhs = code_gen_expr env binop.rhs_operand in
    if binop.dtype = "integer" then
      begin 
      match binop.operator with
      | Add -> L.build_add lhs rhs "__add__" env.builder
      | Subtract -> L.build_sub lhs rhs "__sub__" env.builder
      | Multiply -> L.build_mul lhs rhs "__mul__" env.builder
      | Divide -> L.build_sdiv lhs rhs "__sdiv__" env.builder
      | Modulo -> L.build_srem lhs rhs "__srem__" env.builder
      | EqualTo -> L.build_icmp L.Icmp.Eq lhs rhs "__eq__" env.builder
      | NotEqualTo -> L.build_icmp L.Icmp.Ne lhs rhs "__ne__" env.builder
      | LessThan -> L.build_icmp L.Icmp.Slt lhs rhs "__slt__" env.builder
      | GreaterThan -> L.build_icmp L.Icmp.Sgt lhs rhs "__sgt__" env.builder
      | LessThanOrEqualTo -> L.build_icmp L.Icmp.Sle lhs rhs "__sle__" env.builder
      | GreaterThanOrEqualTo -> L.build_icmp L.Icmp.Sge lhs rhs "__sge__" env.builder
      | And -> L.build_and lhs rhs "__and__" env.builder
      | Or -> L.build_or lhs rhs "__or__" env.builder
      end
    else 
      begin 
        match binop.operator with
        | Add -> L.build_fadd lhs rhs "__fadd__" env.builder
        | Subtract -> L.build_fsub lhs rhs "__fsub__" env.builder
        | Multiply -> L.build_fmul lhs rhs "__fmul__" env.builder
        | Divide -> L.build_fdiv lhs rhs "__fdiv__" env.builder
        | EqualTo -> L.build_fcmp L.Fcmp.Oeq lhs rhs "__feq__" env.builder
        | NotEqualTo -> L.build_fcmp L.Fcmp.One lhs rhs "__fne__" env.builder
        | LessThan -> L.build_fcmp L.Fcmp.Olt lhs rhs "__flt__" env.builder
        | GreaterThan -> L.build_fcmp L.Fcmp.Ogt lhs rhs "__fgt__" env.builder
        | LessThanOrEqualTo -> L.build_fcmp L.Fcmp.Ole lhs rhs "__fle__" env.builder
        | GreaterThanOrEqualTo -> L.build_fcmp L.Fcmp.Oge lhs rhs "__fge__" env.builder
        | And -> L.build_and lhs rhs "__and__" env.builder
        | Or -> L.build_or lhs rhs "__or__" env.builder
        | _ -> raise (CodeGenError "Unsupported operator for float.")
        end

  and code_gen_stmt_list (env: code_gen_env) (stmts: StatementNode.t list) : code_gen_env =
    match stmts with
    | [] -> env
    | stmt :: rest ->
        let env' = code_gen_stmt env stmt in
        (* nothing after an exit is reachable, and LLVM rejects code after a branch *)
        if is_terminated env'.builder then env'
        else code_gen_stmt_list env' rest

  and code_gen_block (env: code_gen_env) (block: BlockNode.t) : code_gen_env =
    let local_env = copy_env env in
    let new_env = List.fold_left code_gen_alloc_variable local_env block.variables in
    let body_env = code_gen_stmt_list new_env block.statements in
    body_env
    
  and code_gen_stmt (env: code_gen_env) (stmt: StatementNode.t) : code_gen_env =
      match stmt with
      | Assign a -> code_gen_assign env a
      | IfElse s -> code_gen_if_else env s
      | For f -> code_gen_for_loop env f
      | While w -> code_gen_while env w 
      | Read  r -> code_gen_read env r
      | Write w -> code_gen_write env w
      | Exit -> code_gen_exit env
      | ProcedureCall node -> code_gen_proc_call env node
      | Block  b -> code_gen_block env b

  and code_gen_function (env: code_gen_env) (func: FunctionDefNode.t) : code_gen_env =
    let local_env = copy_env env in
    let params_types = Array.of_list (List.map get_param_type func.params) in
    let return_type = string_to_lltype func.return_type in
    let func_type = L.function_type return_type params_types in
    let llvm_func =
      match L.lookup_function func.name local_env.the_module with
      | Some f -> f
      | None -> L.declare_function func.name func_type local_env.the_module
    in

    Hashtbl.replace local_env.functions func.name (llvm_func, func_type);

    match func.body with
    | None -> {env with functions = Hashtbl.copy local_env.functions }
    | Some body ->
      let bb_entry = L.append_block context "entry" llvm_func in
      let bb_exit = L.append_block context "exit" llvm_func in
      local_env.exit_target <- Some bb_exit;
      L.position_at_end bb_entry local_env.builder;
      List.iteri (fun i {ParamNode.name;  _} ->
        let param = L.param llvm_func i in
        let alloca = L.build_alloca (L.type_of param) name local_env.builder in
        L.build_store param alloca local_env.builder |> ignore;
        Hashtbl.add local_env.variables name (alloca, (L.type_of param))
      ) func.params;
      let ret_alloca =
        L.build_alloca return_type func.name local_env.builder
      in
      Hashtbl.add local_env.variables func.name (ret_alloca, return_type);
      let _ = code_gen_stmt local_env body in

      if (L.block_terminator (L.insertion_block local_env.builder)) = None then
        L.build_br bb_exit local_env.builder |> ignore;
      L.position_at_end bb_exit local_env.builder;
      (* If the function has no return statement, we need to return a default value *)
      let ret_ , _ = Hashtbl.find local_env.variables func.name in 
      let ret_val = L.build_load return_type ret_ "ret_val" local_env.builder in
      L.build_ret ret_val local_env.builder |> ignore;
      {env with functions = Hashtbl.copy local_env.functions }

  and code_gen_func_call (env: code_gen_env) (call: FunctionCallNode.t) : L.llvalue =
    let func, func_type = match Hashtbl.find_opt env.functions call.name with
      | Some (f, t) -> f, t
      | None -> raise (CodeGenError ("Unknown function: " ^ call.name))
    in
    let args = Array.of_list (List.map (code_gen_expr env) call.params) in
    let call_instr = L.build_call func_type func args call.name env.builder in
    call_instr

  and code_gen_procedure (env: code_gen_env) (proc: ProcedureDefNode.t) : code_gen_env =
    let local_env = copy_env env in
    let params_types = Array.of_list (List.map get_param_type proc.params) in
    let return_type = void_t in
    let proc_type = L.function_type return_type params_types in
    let llvm_proc =
      match L.lookup_function proc.name local_env.the_module with
      | Some f -> f
      | None -> L.declare_function proc.name proc_type local_env.the_module
    in
    Hashtbl.replace local_env.procedures proc.name (llvm_proc, proc_type);

    match proc.body with
    | None -> { env with procedures = Hashtbl.copy local_env.procedures}
    | Some body ->
      let bb_entry = L.append_block context "entry" llvm_proc in
      let bb_exit = L.append_block context "exit" llvm_proc in
      local_env.exit_target <- Some bb_exit;
      L.position_at_end bb_entry local_env.builder;
      List.iteri (fun i {ParamNode.name;  _} ->
        let param = L.param llvm_proc i in
        let alloca = L.build_alloca (L.type_of param) name local_env.builder in
        L.build_store param alloca local_env.builder |> ignore;
        Hashtbl.add local_env.variables name (alloca, (L.type_of param))
      ) proc.params;
      let _ = code_gen_stmt local_env body in
      if (L.block_terminator (L.insertion_block local_env.builder)) = None then
        L.build_br bb_exit local_env.builder |> ignore;
      L.position_at_end bb_exit local_env.builder;
      L.build_ret_void local_env.builder |> ignore;
      { env with procedures = Hashtbl.copy local_env.procedures}


  and code_gen_proc_call (env: code_gen_env) (call: ProcedureCallNode.t) : code_gen_env =
    let proc, proc_type = match Hashtbl.find_opt env.procedures call.name with
      | Some (p,t) -> p, t
      | None -> raise (CodeGenError ("Unknown function: " ^ call.name))
    in
    let args = Array.of_list (List.map (code_gen_expr env) call.params) in

    L.build_call proc_type proc args "" env.builder |> ignore;
    env

  and code_gen_if_else (env: code_gen_env) (node: IfElseNode.t) : code_gen_env = 
    let local_env = copy_env env in
    
    let cond_val_tmp = code_gen_expr local_env node.condition in
    let cond_bool = unify_cond_val local_env.builder cond_val_tmp in
    let parent_fn = L.block_parent (L.insertion_block local_env.builder) in

    let then_bb = L.append_block context "__then__" parent_fn in
    let else_bb = L.append_block context "__else__" parent_fn in
    let merge_bb = L.append_block context "__after__" parent_fn in

    L.build_cond_br cond_bool then_bb else_bb local_env.builder |> ignore;

    (* then block *)
    L.position_at_end then_bb local_env.builder;

    let _ = code_gen_stmt local_env node.then_branch in 

    if (L.block_terminator (L.insertion_block local_env.builder)) = None then
      L.build_br merge_bb local_env.builder |> ignore;

    (* else block *)
    L.position_at_end else_bb local_env.builder;

    (match node.else_branch with
    | Some else_block ->
        let _ = code_gen_stmt local_env else_block in
        if not (is_terminated local_env.builder) then
          L.build_br merge_bb local_env.builder |> ignore
    | None ->
        L.build_br merge_bb local_env.builder |> ignore);

    (* after if *)
    L.position_at_end merge_bb local_env.builder;
    copy_env_w_new_builder env local_env.builder
    


  and code_gen_for_loop (env: code_gen_env) (node: ForNode.t) : code_gen_env =
    let local_env = copy_env env in

    let the_function = L.block_parent (L.insertion_block local_env.builder) in

    let cond_bb = L.append_block context "__for_cond__" the_function in
    let body_bb = L.append_block context "__for_body__" the_function in
    let after_bb     = L.append_block context "__for_end__"  the_function in

    let start_val  = code_gen_expr local_env node.start  in

    (* allocate loop's variable *)
    let loop_var_ptr = L.build_alloca int32_t node.loop_var local_env.builder in
    Hashtbl.add local_env.variables node.loop_var (loop_var_ptr, int32_t);
    L.build_store start_val loop_var_ptr local_env.builder |> ignore;

    let finish_val = code_gen_expr local_env node.finish in

    (* cond block *)
    L.build_br cond_bb local_env.builder |> ignore;
    L.position_at_end cond_bb local_env.builder;


    (* check condition *)
    let cur_val = L.build_load int32_t loop_var_ptr "__cur_val__" local_env.builder in
    let cmp  = (if node.direction = 1 then
                  L.build_icmp L.Icmp.Sle cur_val finish_val "__cmp__" local_env.builder
                else 
                  L.build_icmp L.Icmp.Sge cur_val finish_val "__cmp__" local_env.builder)
    in

    (* branch to body or after *)
    L.build_cond_br cmp body_bb after_bb local_env.builder |> ignore;

    (* body  *)
    let childres_env = copy_env local_env in
    childres_env.exit_target <- Some after_bb;

    L.position_at_end body_bb local_env.builder;
    let _ = code_gen_stmt childres_env node.body in

    (* increment *)
    if not (is_terminated local_env.builder) then begin
      let one = L.const_int int32_t node.direction in
      let next_val = L.build_add (L.build_load int32_t loop_var_ptr "tmp" local_env.builder ) one "next" local_env.builder  in
      L.build_store next_val loop_var_ptr local_env.builder  |> ignore;
      L.build_br cond_bb local_env.builder  |> ignore
    end;

    (* after block *)
    L.position_at_end after_bb local_env.builder;
    copy_env_w_new_builder env local_env.builder

  and code_gen_while (env: code_gen_env) (node: WhileNode.t) : code_gen_env =
    let local_env = copy_env env in
    let the_function = L.block_parent (L.insertion_block local_env.builder) in
    
    let cond_bb = L.append_block context "__while_cond__" the_function in
    let body_bb = L.append_block context "__while_body__" the_function in
    let after_bb = L.append_block context "__while_end__"  the_function in

    (* cond block *)
    L.build_br cond_bb local_env.builder |> ignore;
    L.position_at_end cond_bb local_env.builder;

    let cond_val = code_gen_expr local_env node.condition in
    L.build_cond_br cond_val body_bb after_bb local_env.builder |> ignore;
    
    (* body*)
    let childres_env = copy_env local_env in
    childres_env.exit_target <- Some after_bb;

    L.position_at_end body_bb local_env.builder;
    let _ = code_gen_stmt childres_env node.body in
    
    (* cond jump*)
    if (L.block_terminator (L.insertion_block local_env.builder)) = None then
      L.build_br cond_bb local_env.builder |> ignore;

    (* after block *)
    L.position_at_end after_bb local_env.builder;
    copy_env_w_new_builder env local_env.builder

  and code_gen_read (env : code_gen_env) (readNode: ReadNode.t) : code_gen_env =
    let scanf_func = L.lookup_function "scanf" env.the_module |> Option.get in
    let scanf_t = L.var_arg_function_type int8_t [| L.pointer_type context |] in

    let lhs = (match readNode.var_name with
              | Variable v -> code_gen_get_existing_variable env v true
              | _ -> raise (CodeGenError "Unsupported type in read"))
    in

    let lhs_w_type = (match readNode.var_name with
              | Variable v -> code_gen_get_existing_variable env v false
              | _ -> raise (CodeGenError "Unsupported type in read"))
    in
    let (format_string, format_name) =
      match L.classify_type (L.type_of lhs_w_type) with
      | L.TypeKind.Integer -> ("%d", "scanf_fmt_int")
      | L.TypeKind.Float -> ("%f", "scanf_fmt_float")
      | _ -> raise (CodeGenError "Unsupported type in read")
    in

    let format_string_glob =
      let str_val = L.const_stringz context format_string in
      L.define_global format_name str_val env.the_module
    in

    let format_pointer = L.build_gep int8_t format_string_glob [| L.const_int int32_t 0; L.const_int int32_t 0 |] "fmt_ptr" env.builder in
    let _ = L.build_call scanf_t  scanf_func [| format_pointer ; lhs |] "call_scanf" env.builder in
    env
  
  and code_gen_write (env : code_gen_env) (writeNode: WriteNode.t) : code_gen_env =
    let printf_func = L.lookup_function "printf" env.the_module |> Option.get in
    let printf_t = L.var_arg_function_type int8_t [| L.pointer_type context |] in

    let value = code_gen_expr env writeNode.output in
    let str_val, name, final_value =
    match L.classify_type (L.type_of value) with
    | L.TypeKind.Array -> (value, "print_str", value) (* it is surely a string:)*)
    | L.TypeKind.Integer ->(L.const_stringz context "%d\n", "print_int", value)
    | L.TypeKind.Float | L.TypeKind.BFloat ->
        (* C passes floats to variadic functions such as printf as doubles *)
        let double_value = L.build_fpext value (L.double_type context) "to_double" env.builder in
        (L.const_stringz context "%f\n", "print_float", double_value)
    | L.TypeKind.Pointer ->
        let pointed_ty = L.element_type (L.type_of value) in
        (match L.classify_type pointed_ty with
        | L.TypeKind.Integer ->
            let loaded_val = L.build_load pointed_ty value "loaded_int" env.builder in
            (L.const_stringz context "%d\n", "print_int", loaded_val)
        | L.TypeKind.Float | L.TypeKind.BFloat ->
            let loaded_val = L.build_load float_t value "loaded_float" env.builder in
            (L.const_stringz context "%f\n", "print_float", loaded_val)
        | L.TypeKind.Array | L.TypeKind.Pointer ->(L.const_stringz context "%s\n", "print_str", value)
        | _ ->  (L.const_stringz context "%p\n", "print_pointer", value))
    | _ -> raise (CodeGenError "Unsupported type for write")
  in
  
    let format_string_glob = L.define_global name str_val env.the_module in
    let format_pointer = L.build_gep (L.type_of format_string_glob) format_string_glob [| L.const_int int32_t 0; L.const_int int32_t 0 |] "fmt_ptr" env.builder in
    L.build_call printf_t printf_func [| format_pointer; final_value |] "call_prinf" env.builder |> ignore;
    env
  
  and code_gen_assign (env: code_gen_env) (assignNode: AssignNode.t) =
    let lhs = code_gen_get_existing_variable env assignNode.lhs true in

    if L.is_constant lhs then
      raise (CodeGenError ("You are trying to change constant"))
    else 
      let rhs = code_gen_expr env assignNode.rhs in

      L.build_store rhs lhs env.builder |> ignore;
      env

  and code_gen_exit env =
    match env.exit_target with
    | Some target_bb ->
        L.build_br target_bb env.builder |> ignore;
        env
    | None ->
        failwith "exit statement used outside of loop or block supporting exit"

  and code_gen_module (ast: ProgramNode.t) : L.llmodule =

    let the_module = L.create_module context ast.program_name in 

    let printf_t = L.var_arg_function_type int8_t [| L.pointer_type context |] in
    let _ = L.declare_function "printf" printf_t the_module in
    let scanf_t  = L.var_arg_function_type int8_t [| L.pointer_type context |] in
    let _ = L.declare_function "scanf" scanf_t the_module in

    let builder = L.builder context  in
    let env = { 
      builder = builder;
      the_module = the_module;
      variables = Hashtbl.create 100;
      arrays = Hashtbl.create 100;
      functions = Hashtbl.create 100;
      procedures = Hashtbl.create 100;
      exit_target = None } in
    (* funcs *)
    let env = List.fold_left code_gen_function env ast.functions_def in
    (* procs*)
    let env = List.fold_left code_gen_procedure env ast.procedures_def in
    
    (* main *)
    let main_ty = L.function_type int32_t [||] in
    let main_func = L.define_function "main" main_ty the_module in
    let builder = L.builder_at_end context (L.entry_block main_func) in
    (* vars *)
    let env = List.fold_left code_gen_alloc_variable (copy_env_w_new_builder env builder)  ast.variables in
    (* main block*)
    let _ = code_gen_stmt env ast.mainblock in
    if L.block_terminator (L.insertion_block builder) = None then
      L.build_ret (L.const_int int32_t 0) builder |> ignore;
    the_module

  let code_gen_program (ast: ProgramNode.t) =
    let program_name = ast.program_name ^ ".ll" in
    L.print_module program_name (code_gen_module ast)
end


