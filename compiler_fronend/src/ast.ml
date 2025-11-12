open Token

exception DivisionByZero
exception ModuloByZero
exception InvalidArraySubscript
exception InvalidDataType


(* Expression, Value, Variable *)
module rec ExprNode : sig
  type t =
    | Value of ValNode.t
    | Variable of VarNode.t
    | BinOp of BinaryOpNode.t
    | UnaryOp of ExprNode.t
    | FunctionCall of FunctionCallNode.t

  val get_type : t -> string
end = struct
  type t =
    | Value of ValNode.t
    | Variable of VarNode.t
    | BinOp of BinaryOpNode.t
    | UnaryOp of ExprNode.t
    | FunctionCall of FunctionCallNode.t

  let get_type (expr : t) : string =
    match expr with
    | Value v -> ValNode.get_type v
    | Variable v -> VarNode.get_type v
    | BinOp b -> BinaryOpNode.get_type b 
    | UnaryOp v -> ExprNode.get_type v
    | FunctionCall _ ->  "todo"
end

and ValNode : sig
  type t = 
  | Val of value
  | Array of ArrayNode.t

  val get_type : t -> string
end = struct
  type t = 
    | Val of value
    | Array of ArrayNode.t
  let get_type (var : t) : string = 
    match var with
    | Val IntValue _ -> "integer"
    | Val FloatValue _ -> "float"
    | Val StringValue _ -> "string"
    | Val None -> "none"
    | Array arr -> ArrayNode.get_type arr
    | _ -> failwith "Unknown value type"
end

and VarNode : sig
  type t = 
    | Variable of string * bool * ValNode.t
    | ArraySubscript of ArraySubscriptNode.t
  
  val get_type : t -> string
end = struct
  type t = 
    | Variable of string * bool * ValNode.t
    | ArraySubscript of ArraySubscriptNode.t

  let get_type var = 
    match var with
    | Variable (_, _, v) -> ValNode.get_type v
    | ArraySubscript _ -> ArraySubscriptNode.get_type 
end

and ArrayNode : sig
  type t = {
    start: int;
    end_: int;
    dtype: string;
  }
  val create : int -> int -> string -> t
  val get_type : t -> string
  val length : t -> int
  val get_real_index : t -> int -> int
end = struct
  type t = {
    start: int;
    end_: int;
    dtype: string;
  }
  let create start end_ dtype = { start; end_; dtype }
  let get_type (arr : t) =  arr.dtype
  let length (arr : t) =  abs (arr.end_ - arr.start)
  let get_real_index (arr : t) (idx: int) = idx - arr.start
end

and ArraySubscriptNode : sig
  type t = {
    array_name : string;
    index : ExprNode.t;
  }
  val create : string -> ExprNode.t -> t
  val get_type : string

end = struct
  type t = {
    array_name: string;
    index : ExprNode.t;
  }
  let create array_name index = { array_name; index }
  let get_type  = "array_sub"
end

(* Operators *)

and BinaryOpNode : sig
  type t = {
    operator : binaryOperator;
    lhs_operand : ExprNode.t;
    rhs_operand : ExprNode.t;
    dtype : string;
  }

  val create : binaryOperator -> ExprNode.t -> ExprNode.t -> t
  val get_type : t -> string
  val simplify : t -> ExprNode.t
  val modulo : int -> int -> int
end = struct
  type t = {
    operator : binaryOperator;
    lhs_operand : ExprNode.t;
    rhs_operand : ExprNode.t;
    dtype : string;
  }

  let create operator lhs_operand rhs_operand =
    let lhs_type = ExprNode.get_type lhs_operand in
    let rhs_type = ExprNode.get_type rhs_operand in
    let dtype =
      if lhs_type = "float" || rhs_type = "float" then "float" else "integer"
    in
    { operator; lhs_operand; rhs_operand; dtype }

  let get_type op = op.dtype

  let modulo x y =
    let result = x mod y in
    if result >= 0 then result
    else result + y

  let simplify expr =
    let open ExprNode in
    let open ValNode in

    let extract_number = function
      | Val (IntValue i) -> Some (`Int i)
      | Val (FloatValue f) -> Some (`Float f)
      | _ -> None
    in
  
    let apply_op op_int op_float a b =
      match a, b with
      | `Int x, `Int y -> Value (Val (IntValue (op_int x y)))
      | `Float x, `Float y -> Value (Val (FloatValue  (op_float x y)))
      | `Int x, `Float y -> Value (Val (FloatValue (op_float (float_of_int x) y)))
      | `Float x, `Int y ->  Value (Val (FloatValue (op_float x (float_of_int y))))
    in

    match expr with
    | { operator; lhs_operand = Value lhs_val; rhs_operand = Value rhs_val; _ } -> (
        match extract_number lhs_val, extract_number rhs_val with
        | Some a, Some b -> 
            begin
              match operator with
              | Add -> apply_op ( + ) ( +. ) a b
              | Subtract -> apply_op ( - ) ( -. ) a b
              | Multiply -> apply_op ( * ) ( *. ) a b
              | Divide ->
                begin match a, b with
                | `Int _, `Int 0 | `Float _, `Float 0.0 -> raise DivisionByZero
                | _ -> apply_op ( / ) ( /. ) a b
                end
              | Modulo ->
                begin 
                match a, b with
                | _, `Int 0 -> raise ModuloByZero
                | `Int x, `Int y -> Value (Val (IntValue ( modulo x y)))
                | _ -> raise InvalidDataType
                end
              | _ -> BinOp expr
              end
        | _ -> BinOp expr
      )
    | _ -> BinOp expr
end

(* Function Call *)
and FunctionCallNode : sig 
  type t = {
    name : string;
    params : ExprNode.t list;
  }
  val create : string -> ExprNode.t list -> t
end = struct
  type t = {
    name : string;
    params : ExprNode.t list;
  }
  let create name params = { name; params }
end


(* Assign *)
module AssignNode = struct
  type t = {
    lhs : VarNode.t;
    rhs : ExprNode.t;
  }

  let create lhs rhs = { lhs; rhs }
  let same_types lhs rhs =
    let lhs_type = ExprNode.get_type lhs in
    let rhs_type = ExprNode.get_type rhs in
    lhs_type = rhs_type
end


(* Statements *)
module rec StatementNode : sig
  type t =
  | ProcedureCall of ProcedureCallNode.t
  | IfElse of IfElseNode.t
  | While of WhileNode.t
  | For of ForNode.t
  | Read of ReadNode.t
  | Write of WriteNode.t
  | Block of BlockNode.t
  | Assign of AssignNode.t
  | Exit
end = struct
  type t =
    | ProcedureCall of ProcedureCallNode.t
    | IfElse of IfElseNode.t
    | While of WhileNode.t
    | For of ForNode.t
    | Read of ReadNode.t
    | Write of WriteNode.t
    | Block of BlockNode.t
    | Assign of AssignNode.t
    | Exit
end

and ProcedureCallNode : sig
  type t = {
    name: string;
    params: ExprNode.t list;
  }
  val create : string -> ExprNode.t list -> t
end = struct
  type t = {
    name: string;
    params: ExprNode.t list;
  }
  let create name params = { name; params }
end


and IfElseNode : sig
  type t = {
    condition: ExprNode.t;
    then_branch: StatementNode.t;
    else_branch: StatementNode.t option;
  }
  val create : ExprNode.t -> StatementNode.t -> StatementNode.t option -> t
end = struct
  type t = {
    condition: ExprNode.t;
    then_branch: StatementNode.t ;
    else_branch: StatementNode.t option;
  }
  let create condition then_branch else_branch =
    { condition; then_branch; else_branch }
end

and WhileNode : sig
  type t = {
    condition: ExprNode.t;
    body: StatementNode.t ;
  }
  val create : ExprNode.t -> StatementNode.t  -> t
end = struct
  type t = {
    condition: ExprNode.t;
    body: StatementNode.t ;
  }
  let create condition body = { condition; body }
end

and ForNode : sig
  type t = {    
  loop_var: string;
  start: ExprNode.t;
  finish: ExprNode.t;
  direction: int;
  body: StatementNode.t ;
}
  val create : string -> ExprNode.t -> ExprNode.t -> int -> StatementNode.t  -> t
end = struct
  type t = {    
    loop_var: string;
    start: ExprNode.t;
    finish: ExprNode.t;
    direction: int;
    body: StatementNode.t ;
  }
  let create loop_var start finish direction body =
    { loop_var; start; finish; direction; body }
end


and ReadNode: sig
  type t = {
    var_name: ExprNode.t;
  }
  val create : ExprNode.t -> t
end = struct
  type t = {
    var_name: ExprNode.t;
  }
  let create var_name = { var_name }
end 

and WriteNode: sig
  type t = {
    output: ExprNode.t;
  }
  val create : ExprNode.t -> t
end = struct
  type t = {
    output: ExprNode.t;
  }
  let create output = { output }
end

and BlockNode: sig
  type t = {
    variables: VarNode.t list;
    statements: StatementNode.t list;
  }
  val create : VarNode.t list -> StatementNode.t list -> t
end = struct
  type t = {
    variables: VarNode.t list;
    statements: StatementNode.t list;
  }
  let create variables statements = { variables; statements }
end


module ParamNode = struct
  type t = {
    name: string;
    dtype: string;
  }
  let create name dtype = { name; dtype }
  let get_type param = param.dtype
end

module FunctionDefNode = struct
  type t = {
    name: string;
    params: ParamNode.t list;
    return_type: string;
    body: StatementNode.t option;
    is_forward: bool;
  }
  let create name params return_type body is_forward = 
    {name; params; return_type; body; is_forward }
  
end

module ProcedureDefNode = struct
  type t = {
    name: string;
    params: ParamNode.t list;
    body: StatementNode.t option;
    is_forward: bool;
  }
  let create name params body is_forward = 
    { name; params; body; is_forward }
end

module ProgramNode = struct
  type t = {
    program_name: string;
    variables: VarNode.t list;
    procedures_def: ProcedureDefNode.t list;
    functions_def: FunctionDefNode.t list;
    mainblock: StatementNode.t;
  }
  let create program_name variables procedures_def functions_def mainblock = 
    { program_name; variables; procedures_def; functions_def; mainblock }
end


