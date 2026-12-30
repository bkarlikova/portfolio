exception LexerError of string
val is_digit : char -> bool
val is_number : char -> bool
val is_hex_number : char -> bool
val is_oct_number : char -> bool
val is_letter : char -> bool
val is_letter_or_dash_or_digit : char -> bool
val to_string : char list -> string
val to_string_rev : char list -> string
val hex_to_dec : char list -> int
val oct_to_dec : char list -> int
val int_or_float : string -> Token.token
val negate_number : Token.token -> Token.token
val parse_text : char list -> Token.token * char list
val parse_number : char list -> Token.token * char list
val parse_hex_number : char list -> Token.token * char list
val parse_oct_number : char list -> Token.token * char list
val parse_identifier : char list -> Token.token * char list
val lexer : char list -> Token.token list
val get_list_of_chars : string -> char list
val token_to_string : Token.token -> string
