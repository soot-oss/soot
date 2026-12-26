# Using the Jimple parser

Soot can write a Java class as text in its Jimple intermediate representation
and read that text back into a class file. In this example, you will change
a greeting in Jimple and run both versions of the program.

## Compile the example

Use a JDK and the Soot JAR with dependencies. If you are building from this
repository, run `mvn package` at the repository root and use
`target/sootclasses-trunk-jar-with-dependencies.jar`.

Copy the JAR to an empty directory as `soot.jar`. Run all the following
commands in that directory. Save this program as `Greeting.java`.

```java
public class Greeting {
    public static void main(String[] args) {
        System.out.println("from Java");
    }
}
```

```sh
javac Greeting.java
java -cp . Greeting
```

The program prints `from Java`.

## Write and edit the Jimple file

```sh
java -jar soot.jar -pp -cp . -f jimple -d . Greeting
```

The arguments after the JAR name go to Soot. Here, `-cp .` puts the current
directory on Soot's classpath and `-pp` includes the default classpath so
Soot can resolve the Java runtime classes. Pass the class name `Greeting`
without a file extension.

The output format (`-f jimple`) and directory (`-d .`) put `Greeting.jimple`
next to `Greeting.class`. Open the text file and find the call to `println`
in `main`. The local variable name may differ.

```text
virtualinvoke $r1.<java.io.PrintStream: void println(java.lang.String)>("from Java");
```

Change only the string literal to `"from Jimple"` and save the file.

## Parse Jimple and run the new class

```sh
java -jar soot.jar -pp -cp . -src-prec jimple -f class -d rebuilt Greeting
java -cp rebuilt Greeting
java -cp . Greeting
```

The first run of `Greeting` prints `from Jimple`. The second prints
`from Java` because the original class file is still in the current directory.

Both files define the same class. By default, Soot looks for a class file
first. The `-src-prec jimple` option reverses that preference, so Soot
reads the edited text and falls back to class files for dependencies.
Try repeating the last three commands without `-src-prec jimple`. Both runs
should now print `from Java`.

For the full syntax, see the [Jimple grammar](../../src/main/grammar/jimple.scc).

Based on [Patrice Pominville's original tutorial](jimpleParser.tex).
