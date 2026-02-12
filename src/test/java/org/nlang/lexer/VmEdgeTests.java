package org.nlang.lexer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.nlang.Main;
import org.nlang.parser.Environment;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.nlang.lexer.IterableTests.sanitize;

class VmEdgeTests {

    private final ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
    private final ByteArrayOutputStream errStream = new ByteArrayOutputStream();
    private final PrintStream originalOut = System.out;
    private final PrintStream originalErr = System.err;
    private Environment environment;

    @BeforeEach
    public void setUp() {
        environment = new Environment();
        System.setOut(new PrintStream(outputStream));
        System.setErr(new PrintStream(errStream));
    }

    @AfterEach
    public void tearDown() {
        System.setOut(originalOut);
        System.setErr(originalErr);
    }

    private void run(String code) {
        Main.processInput(code, environment);
    }

    @Test
    void test_ForInOverString() {
        String test = """
                make s = "abc";
                for x in s {
                    print(x);
                }
                """;
        run(test);
        String expected = """
                a
                b
                c
                """;
        assertEquals(sanitize(expected), sanitize(outputStream.toString()));
        assertTrue(errStream.toString().isEmpty());
    }

    @Test
    void test_ObjectIndexAssignment() {
        String test = """
                make obj = {};
                obj["k"] = 12;
                print(obj.k);
                """;
        run(test);
        assertEquals("12" + System.lineSeparator(), outputStream.toString());
        assertTrue(errStream.toString().isEmpty());
    }

    @Test
    void test_LenBuiltinForStringAndList() {
        String test = """
                make s = "test";
                make a = [1,2,3];
                print(len(s));
                print(len(a));
                """;
        run(test);
        String expected = """
                4
                3
                """;
        assertEquals(sanitize(expected), sanitize(outputStream.toString()));
        assertTrue(errStream.toString().isEmpty());
    }

    @Test
    void test_OutParamWritesToExistingVar() {
        String test = """
                make z = 1;
                func add(x,y,out z){
                    z = x + y;
                }
                add(2,3,z);
                print(z);
                """;
        run(test);
        assertEquals("5" + System.lineSeparator(), outputStream.toString());
        assertTrue(errStream.toString().isEmpty());
    }

    @Test
    void test_OutParamDefinesVarIfMissing() {
        String test = """
                func add(x,y,out z){
                    z = x + y;
                }
                add(2,3,z);
                print(z);
                """;
        run(test);
        assertEquals("5" + System.lineSeparator(), outputStream.toString());
        assertTrue(errStream.toString().isEmpty());
    }
}
