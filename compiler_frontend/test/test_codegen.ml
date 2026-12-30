open OUnit2
open Semestral.Lexer
open Semestral.Parser
open Semestral.CodeGen

let generate source =
  source |> get_list_of_chars |> lexer |> parse_program |> CodeGen.code_gen_module

let assert_valid_module the_module =
  match Llvm_analysis.verify_module the_module with
  | None -> ()
  | Some reason ->
    assert_failure (reason ^ "\n" ^ Llvm.string_of_llmodule the_module)

let run_command command =
  let output = Unix.open_process_in command in
  let text = In_channel.input_all output in
  match Unix.close_process_in output with
  | Unix.WEXITED 0 -> text
  | _ -> assert_failure ("Command failed: " ^ command)

(* Running the compiled program catches mistakes that are still valid IR *)
let run_program ctxt ~input source =
  let the_module = generate source in
  assert_valid_module the_module;
  let dir = bracket_tmpdir ctxt in
  let in_dir name = Filename.quote (Filename.concat dir name) in
  Llvm.print_module (Filename.concat dir "program.ll") the_module;
  Out_channel.with_open_text (Filename.concat dir "input.txt")
    (fun channel -> output_string channel input);
  run_command (Printf.sprintf "clang -w %s -o %s" (in_dir "program.ll") (in_dir "program"))
  |> ignore;
  run_command (Printf.sprintf "%s < %s" (in_dir "program") (in_dir "input.txt"))

let prints ?(input = "") expected source ctxt =
  assert_equal ~printer:String.escaped expected (run_program ctxt ~input source)

let test_unknown_variable _ =
  assert_raises (CodeGenError "Unknown variable: y") (fun () ->
    generate "program p; var x : integer; begin x := y; end.")

let test_array_size _ =
  let the_module = generate
    "program p; var a : array [0 .. 9] of integer; begin a[9] := 1; end." in
  let main = Option.get (Llvm.lookup_function "main" the_module) in
  match Llvm.instr_begin (Llvm.entry_block main) with
  | Llvm.At_end _ -> assert_failure "main has no instructions"
  | Llvm.Before alloca ->
    let instruction = Llvm.string_of_llvalue alloca in
    assert_bool instruction
      (String.starts_with ~prefix:"  %a = alloca [10 x i32]" instruction)

let () =
  run_test_tt_main (
    "code generation tests" >::: [
      "integer arithmetic" >:: prints "17\n1\n"
        "program p; var x : integer;
         begin x := 5; writeln(x * 3 + 2); writeln(x mod 2); end.";
      "integer division" >:: prints "3\n"
        "program p; var x : integer; begin x := 7; writeln(x div 2); end.";
      "integer constant" >:: prints "30\n"
        "program p; const c = 30; begin writeln(c); end.";
      "float constant" >:: prints "3.500000\n"
        "program p; const c = 3.5; begin writeln(c); end.";
      "string literal" >:: prints "hello"
        "program p; begin write('hello'); end.";
      "read input" >:: prints ~input:"21\n" "42\n"
        "program p; var x : integer; begin readln(x); writeln(x * 2); end.";
      "if takes the then branch" >:: prints "1\n"
        "program p; var x : integer;
         begin x := 5; if x > 3 then writeln(1) else writeln(2); end.";
      "if takes the else branch" >:: prints "2\n"
        "program p; var x : integer;
         begin x := 1; if x > 3 then writeln(1) else writeln(2); end.";
      "for to" >:: prints "1\n2\n3\n"
        "program p; var i : integer; begin for i := 1 to 3 do writeln(i); end.";
      "for downto" >:: prints "3\n2\n1\n"
        "program p; var i : integer; begin for i := 3 downto 1 do writeln(i); end.";
      "while" >:: prints "0\n1\n2\n"
        "program p; var x : integer;
         begin x := 0; while x < 3 do begin writeln(x); x := x + 1; end; end.";
      "exit leaves a while loop" >:: prints "0\n1\n9\n"
        "program p; var x : integer;
         begin
           x := 0;
           while x < 5 do begin
             if x = 2 then begin exit; end;
             writeln(x);
             x := x + 1;
           end;
           writeln(9);
         end.";
      "exit in an else branch" >:: prints "1\n2\n9\n"
        "program p; var i : integer;
         begin
           for i := 1 to 5 do begin
             if i < 3 then writeln(i) else begin exit; end;
           end;
           writeln(9);
         end.";
      "exit directly in a for body" >:: prints "1\n"
        "program p; var i : integer;
         begin
           for i := 1 to 5 do begin writeln(i); exit; end;
         end.";
      "statements after exit are skipped" >:: prints "9\n"
        "program p; var i : integer;
         begin
           for i := 1 to 5 do begin exit; writeln(i); end;
           writeln(9);
         end.";
      "array with a negative lower bound" >:: prints "-2\n0\n2\n"
        "program p; var a : array [-2 .. 2] of integer; var i : integer;
         begin
           for i := -2 to 2 do a[i] := i;
           writeln(a[-2]); writeln(a[0]); writeln(a[2]);
         end.";
      "array includes its upper bound" >:: test_array_size;
      "recursive function" >:: prints "120\n"
        "program p;
         function fact(n : integer) : integer;
         begin
           if n < 2 then fact := 1 else fact := n * fact(n - 1);
         end;
         begin writeln(fact(5)); end.";
      "exit returns from a function" >:: prints "1\n"
        "program p;
         function f(n : integer) : integer;
         begin
           f := 1;
           if n > 0 then begin exit; end;
           f := 2;
         end;
         begin writeln(f(5)); end.";
      "forward declaration" >:: prints "1\n"
        "program p;
         function odd(n : integer) : integer; forward;
         function even(n : integer) : integer;
         begin if n = 0 then even := 1 else even := odd(n - 1); end;
         function odd(n : integer) : integer;
         begin if n = 0 then odd := 0 else odd := even(n - 1); end;
         begin writeln(even(10)); end.";
      "procedure call" >:: prints "7\n"
        "program p;
         procedure show(n : integer);
         begin writeln(n); end;
         begin show(7); end.";
      "unary minus binds tighter than addition" >:: prints "2\n"
        "program p; var x : integer; begin x := 3; writeln(-x + 5); end.";
      "unknown variable" >:: test_unknown_variable;
    ])
