
open Semestral.Parser
open Semestral.Lexer
open Semestral.CodeGen
(*open Semestral.AstPrinter*)

let () =
    (*let file_name = Sys.argv.(1) in*)
    (* let file_name = "../samples/fibonacci.mila" in
    let ic = open_in file_name in
    let program_string = In_channel.input_all ic in
    close_in ic; *)
    let program_string = "
    program foo;
    var i : integer;
    begin
        readln(i);
        readln(i);
        readln(i);
        writeln(i);
    end." in
    
    let input = program_string |> get_list_of_chars in
    let tokens = lexer input in
    let ast = parse_program tokens in
    (*AstPrinter.print_program ast;*)
    CodeGen.code_gen_program ast;

