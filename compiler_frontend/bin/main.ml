open Semestral.Parser
open Semestral.Lexer
open Semestral.CodeGen
open Semestral.Ast

let read_file path = In_channel.with_open_text path In_channel.input_all

let compile path =
  let ast = read_file path |> get_list_of_chars |> lexer |> parse_program in
  CodeGen.code_gen_program ast;
  Printf.printf "Wrote %s.ll\n" ast.ProgramNode.program_name

let fail message =
  prerr_endline ("Error: " ^ message);
  exit 1

let () =
  match Sys.argv with
  | [| _; path |] ->
    (try compile path with
     | LexerError message
     | ParserError message
     | ArraySizeError message
     | CodeGenError message
     | Failure message
     | Sys_error message -> fail message)
  | _ -> fail "usage: semestral <source file>"
