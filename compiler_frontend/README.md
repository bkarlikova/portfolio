# Compiler Frontend

A compiler frontend for a small Pascal-like language, written in **OCaml**. It turns source code into **LLVM IR**, which `clang` can then compile to a native program.

```
source code → lexer → tokens → parser → AST → code generation → LLVM IR
```

## Example

[`examples/factorial.mila`](examples/factorial.mila):

```pascal
function fact(n : integer) : integer;
begin
    if n < 2 then
        fact := 1
    else
        fact := n * fact(n - 1);
end;
```

The start of the generated LLVM IR:

```llvm
define i32 @fact(i32 %0) {
entry:
  %n = alloca i32, align 4
  store i32 %0, ptr %n, align 4
  %fact = alloca i32, align 4
  %n1 = load i32, ptr %n, align 4
  %__slt__ = icmp slt i32 %n1, 2
  %__boolcast__ = icmp ne i1 %__slt__, false
  br i1 %__boolcast__, label %__then__, label %__else__
```

## Supported language

- Integer variables, integer and float constants, string literals
- Arrays with custom bounds, such as `array [-20 .. 20] of integer`
- Functions and procedures with parameters, recursion and forward declarations
- `if`/`else`, `while`, `for` (`to` and `downto`) and `exit`
- Decimal, hexadecimal (`$FF`) and octal (`&77`) numbers
- Input and output with `readln`, `write` and `writeln`

Constant arithmetic such as `3 + 1 * 4` is evaluated while parsing.

**Limitations:** there are no float variables, functions cannot use global variables, and there is no separate type-checking step.

## Code structure

| File | Purpose |
|---|---|
| [`src/lexer.ml`](src/lexer.ml) | Splits the source into tokens |
| [`src/parser.ml`](src/parser.ml) | Recursive descent parser that builds the AST |
| [`src/ast.ml`](src/ast.ml) | AST definition and constant folding |
| [`src/codeGen.ml`](src/codeGen.ml) | Generates LLVM IR from the AST |
| [`test/`](test) | Unit tests for the lexer, parser and code generation |

The code generation tests compile small programs, run them and compare their output.

## Running it

Requires OCaml, dune, `clang`, LLVM 19 and the opam packages `llvm` and `ounit2`.

```bash
dune exec semestral -- examples/factorial.mila   # writes factorial.ll
clang factorial.ll -o factorial && ./factorial
dune test
```

On macOS with Homebrew, the linker can confuse `libLLVM.dylib` with the OCaml library `libllvm.a`. If linking fails, run this first:

```bash
export OCAMLPARAM="_,ccopt=$(opam var lib)/llvm/libllvm.a"
```
