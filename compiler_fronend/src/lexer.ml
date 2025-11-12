open Token


exception LexerError of string
let is_digit ch =
  Char.code ch >= Char.code '0' && Char.code ch <= Char.code '9'
let is_number ch =
  is_digit ch ||
  Char.code ch = Char.code '.' 

let is_hex_number ch = 
  is_digit ch ||
  Char.code ch >= Char.code 'a' && Char.code ch <= Char.code 'f' ||
  Char.code ch >= Char.code 'A' && Char.code ch <= Char.code 'F' 

let is_oct_number ch = 
  Char.code ch >= Char.code '0' && Char.code ch <= Char.code '7'

let is_letter ch =
  Char.code ch >= Char.code 'a' && Char.code ch <= Char.code 'z' ||
  Char.code ch >= Char.code 'A' && Char.code ch <= Char.code 'Z'


let is_letter_or_dash_or_digit ch =
    Char.code ch = Char.code '_'  || is_letter ch || is_digit ch

let to_string chars = chars |> List.to_seq |> String.of_seq
let to_string_rev chars = chars |> List.rev |> List.to_seq |> String.of_seq


let hex_to_dec str = 
  let rec helper acc base rest = 
    match rest with
    | [] -> acc
    | head :: tail -> 
        let digit = 
          match head with
          | '0' .. '9' ->  Char.code head - Char.code '0'
          | 'a' .. 'f' -> Char.code head - Char.code 'a' + 10
          | 'A' .. 'F' -> Char.code head - Char.code 'A' + 10
          | _ -> raise (LexerError ("Invalid hex digit"))
        in
        helper (acc + base * digit) (base * 16) tail
  in
  helper 0 1 (List.rev str)

let oct_to_dec str =
  let rec helper acc base rest = 
    match rest with
    | [] -> acc
    | head :: tail -> 
        let digit = Char.code head - Char.code '0' in 
        helper (acc + base * digit) (base * 8) tail
  in
  helper 0 1 (List.rev str)

let int_or_float str = 
  try
    let num = int_of_string str in
    Value (IntValue num)
  with Failure _ ->
    Value (FloatValue (float_of_string str))

let negate_number num = 
  match num with
  | Value (IntValue n) -> Value (IntValue (-n))
  | Value (FloatValue f) -> Value (FloatValue (-.f))
  | _ -> raise (LexerError ( "Cannot negate this value"))


let parse_text input  =
  let rec helper rest acc = 
    match rest with
    | '\'' :: tail -> (Value (StringValue (to_string_rev acc)), tail)
    | [] -> raise (LexerError ( "Unterminated string literal"))
    | head :: tail -> helper tail (head :: acc)
  in
  helper input []

let parse_number input =
  let rec helper rest acc = 
    match rest with
    | head :: tail when is_number head -> helper tail (head :: acc)
    | any -> (int_or_float (to_string_rev acc), any)
  in
  helper input []

let parse_hex_number input  =
  let rec helper rest acc = 
    match rest with
    | head :: tail when is_hex_number head -> helper tail (head :: acc)
    | any -> (Value (IntValue  (hex_to_dec (List.rev acc))), any)
  in
  helper input []

let parse_oct_number input =
  let rec helper rest acc = 
    match rest with
    | head :: tail when is_oct_number head -> helper tail (head :: acc)
    | any -> (Value (IntValue  (oct_to_dec (List.rev acc))), any)
  in
  helper input []

let parse_identifier input =
  let rec helper rest acc = 
    match rest with
    | head :: tail when is_letter_or_dash_or_digit head -> helper tail (head :: acc)
    | any ->       
      if StringSet.mem (to_string_rev acc) keyword_set then
        if (to_string_rev acc) = "mod"  then 
          (BinaryOperator Modulo, any)
        else if (to_string_rev acc) = "div" then
          (BinaryOperator Divide, any)
        else if (to_string_rev acc) = "and" then
          (BinaryOperator And, any)
        else if (to_string_rev acc) = "or" then
          (BinaryOperator Or, any)
        else if (to_string_rev acc) = "write" then
          (Keyword "writeln", any)
        else 
          (Keyword (to_string_rev acc), any)
      else
        (Identifier (to_string_rev acc), any)
  in
  if is_letter (List.hd input) then
    helper input []
  else
    raise (LexerError ("Invalid identifier: " ^ to_string input))



let lexer (input: char list) = 
  let rec helper (acc: token list) (rest: char list) (last_token: token) = 
    match rest, last_token with
    | [], _ -> List.rev acc
    | ' ' :: tail, _ 
    | '\t' :: tail, _
    | '\r' :: tail, _ 
    | '\n' :: tail, _ -> helper acc tail last_token
    | '+' :: '=' :: tail, _ -> helper (BinaryOperator Add :: List.hd acc :: Assign :: acc) tail (BinaryOperator Add)
    | '-' :: '=' :: tail, _ -> helper (BinaryOperator Subtract :: List.hd acc :: Assign :: acc) tail (BinaryOperator Subtract)
    | '*' :: '=' :: tail, _ -> helper (BinaryOperator Multiply :: List.hd acc :: Assign :: acc) tail (BinaryOperator Multiply)
    | '<' :: '>' :: tail, _ -> helper (BinaryOperator NotEqualTo :: acc) tail (BinaryOperator NotEqualTo)
    | '<' :: '=' :: tail, _ -> helper (BinaryOperator LessThanOrEqualTo :: acc) tail (BinaryOperator LessThanOrEqualTo)
    | '>' :: '=' :: tail, _ -> helper (BinaryOperator GreaterThanOrEqualTo :: acc) tail (BinaryOperator GreaterThanOrEqualTo)
    | ':' :: '=' :: tail, _ -> helper (Assign :: acc) tail (Assign)
    | '.' :: '.' :: tail, _ -> helper (DoubleDot :: acc) tail DoubleDot
    | '=' :: tail, _ -> helper (BinaryOperator EqualTo :: acc) tail (BinaryOperator EqualTo)
    | '+' :: tail, _ -> helper (BinaryOperator Add :: acc) tail (BinaryOperator Add)
    | '-' :: tail, Value _ 
    | '-' :: tail, Identifier _  
    | '-' :: tail, BraceClose 
    | '-' :: tail, ParenClose -> helper (BinaryOperator Subtract :: acc) tail (BinaryOperator Subtract)
    | '-' :: tail, _ -> helper (UnaryOperator Minus :: acc) tail (UnaryOperator Minus)
    | '*' :: tail, _ -> helper (BinaryOperator Multiply :: acc) tail (BinaryOperator Multiply)
    | '<' :: tail, _ -> helper (BinaryOperator LessThan :: acc) tail (BinaryOperator LessThan)
    | '>' :: tail, _ -> helper (BinaryOperator GreaterThan :: acc) tail (BinaryOperator GreaterThan)
    | '(' :: tail, _ -> helper (ParenOpen :: acc) tail ParenOpen
    | ')' :: tail, _ -> helper (ParenClose :: acc) tail ParenClose
    | '[' :: tail, _ -> helper (BraceOpen :: acc) tail BraceOpen
    | ']' :: tail, _ -> helper (BraceClose :: acc) tail BraceClose
    | ';' :: tail, _ -> helper (Semicolon :: acc) tail Semicolon
    | ',' :: tail, _ -> helper (Comma :: acc) tail Comma
    | ':' :: tail, _ -> helper (Colon :: acc) tail Colon
    | '.' :: tail, _ -> helper (Dot :: acc) tail Dot
    | '\'' :: tail, _ -> 
        let str_token, rest = parse_text tail in
        helper (str_token :: acc) rest str_token
    | '$' :: tail, sign -> 
        let number, rest = parse_hex_number tail in
        if sign = UnaryOperator Minus then
          let neg_num = negate_number number in 
          helper (neg_num :: (List.tl acc)) rest neg_num
        else 
          helper (number :: acc) rest number
    | '&' :: tail, sign -> 
        let number, rest = parse_oct_number tail in
        if sign = UnaryOperator Minus then
          let neg_num = negate_number number in 
          helper (neg_num :: (List.tl acc)) rest neg_num
        else 
          helper (number :: acc) rest number
    | head :: tail, sign -> 
        if is_letter head then
          let token, rest = parse_identifier (head :: tail) in
          helper (token :: acc) rest token
        else if is_number head then
          let number, rest = parse_number (head :: tail) in
          if sign = UnaryOperator Minus then
            let neg_num = negate_number number in 
            helper (neg_num :: (List.tl acc)) rest neg_num
          else 
            helper (number :: acc) rest number
        else
          failwith ("Invalid or forgotten character: " ^ to_string rest)
  in
  helper [] input Dot

let get_list_of_chars s = List.init (String.length s) (String.get s)

let token_to_string = function
  | Value (IntValue n) -> "IntValue(" ^ string_of_int n ^ ")"
  | Value (FloatValue f) -> "FloatValue(" ^ string_of_float f ^ ")"
  | Value (StringValue s) -> "StringValue(\"" ^ s ^ "\")"
  | Value (ArrayValue v) -> "ArrayValue(" ^ String.concat ", " (List.map (function
      | IntValue n -> string_of_int n
      | FloatValue f -> string_of_float f
      | StringValue s -> "\"" ^ s ^ "\""
      | _ -> "Unknown") v) ^ ")"
  | Value None -> "Value(None)"
  | BinaryOperator op -> "BinaryOperator(" ^ (match op with
      | Add -> "Add"
      | Subtract -> "Subtract"
      | Multiply -> "Multiply"
      | Divide -> "Divide"
      | Modulo -> "Modulo"
      | EqualTo -> "EqualTo"
      | NotEqualTo -> "NotEqualTo"
      | LessThan -> "LessThan"
      | GreaterThan -> "GreaterThan"
      | LessThanOrEqualTo -> "LessThanOrEqualTo"
      | GreaterThanOrEqualTo -> "GreaterThanOrEqualTo"
      | And -> "And"
      | Or -> "Or"
      ) ^ ")"
  | UnaryOperator Minus -> "UnaryOperator(Minus)"
  | Keyword s -> "Keyword(" ^ s ^ ")"
  | Identifier s -> "Identifier(" ^ s ^ ")"
  | ParenOpen -> "ParenOpen"
  | ParenClose -> "ParenClose"
  | BraceOpen -> "BraceOpen"
  | BraceClose -> "BraceClose"
  | Semicolon -> "Semicolon"
  | Comma -> "Comma"
  | Colon -> "Colon"
  | Dot -> "Dot"
  | DoubleDot -> "DoubleDot"
  | Assign -> "Assign"