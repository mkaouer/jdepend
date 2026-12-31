package jdepend.framework;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;

/**
 * @author <b>Mike Clark</b>
 * @author Clarkware Consulting, Inc.
 */

public class JarFileParserTest extends JDependTestCase {

    private File jarFile;
    private File zipFile;

    public JarFileParserTest(String name) {
        super(name);
    }

    protected void setUp() {
        super.setUp();

        jarFile = new File(getTestDataDir() + "test.jar");
        zipFile = new File(getTestDataDir() + "test.zip");
    }

    protected void tearDown() {
        super.tearDown();
    }

    public void testInvalidJarFile() throws IOException {

        JavaClassBuilder builder = new JavaClassBuilder();
        File bogusFile = new File(getTestDataDir() + "bogus.jar");

        try {

            builder.buildClasses(bogusFile);
            fail("Should raise IOException");

        } catch (IOException expected) {
            assertTrue(true);
        }
    }

    public void testInvalidZipFile() throws IOException {

        JavaClassBuilder builder = new JavaClassBuilder();
        File bogusFile = new File(getTestDataDir() + "bogus.zip");

        try {

            builder.buildClasses(bogusFile);
            fail("Should raise IOException");

        } catch (IOException expected) {
            assertTrue(true);
        }
    }

    public void testJarFile() throws IOException {

        JavaClassBuilder builder = new JavaClassBuilder();

        Collection classes = builder.buildClasses(jarFile);
        assertEquals(5, classes.size());

        assertClassesExist(classes);
        assertInnerClassesExist(classes);
    }

    public void testJarFileWithoutInnerClasses() throws IOException {

        FileManager fm = new FileManager();
        fm.acceptInnerClasses(false);

        JavaClassBuilder builder = new JavaClassBuilder(fm);

        Collection classes = builder.buildClasses(jarFile);
        assertEquals(4, classes.size());

        assertClassesExist(classes);
    }

    public void testZipFile() throws IOException {

        JavaClassBuilder builder = new JavaClassBuilder();

        Collection classes = builder.buildClasses(zipFile);
        assertEquals(5, classes.size());

        assertClassesExist(classes);
        assertInnerClassesExist(classes);
    }

    public void testZipFileWithoutInnerClasses() throws IOException {

        FileManager fm = new FileManager();
        fm.acceptInnerClasses(false);

        JavaClassBuilder builder = new JavaClassBuilder(fm);

        Collection classes = builder.buildClasses(zipFile);
        assertEquals(4, classes.size());

        assertClassesExist(classes);
    }
    
    public void testCountClasses() throws IOException {

        JDepend jdepend = new JDepend();
        jdepend.addDirectory(getTestDataDir());

        jdepend.analyzeInnerClasses(true);
        assertEquals(10, jdepend.countClasses());

        jdepend.analyzeInnerClasses(false);
        assertEquals(8, jdepend.countClasses());
    }

    public void testSkipsModuleInfoAndVersionedEntries() {
        FileManager fm = new FileManager();
        assertFalse(fm.acceptClassFileName("module-info.class"));
        assertFalse(fm.acceptClassFileName("META-INF/versions/11/a/B.class"));
        assertTrue(fm.acceptClassFileName("a/B.class"));
    }

    public void testBadEntryDoesNotDiscardArchive() throws IOException {

        File jar = File.createTempFile("mixed", ".jar");
        jar.deleteOnExit();

        JarOutputStream out = new JarOutputStream(new FileOutputStream(jar));
        try {
            out.putNextEntry(new ZipEntry("Bad.class"));
            out.write(new byte[] { 0, 1, 2, 3 });
            out.putNextEntry(new ZipEntry("Good.class"));
            InputStream in = getClass().getResourceAsStream(
                    "/jdepend/framework/ExampleInterface.class");
            try {
                int b;
                while ((b = in.read()) != -1) {
                    out.write(b);
                }
            } finally {
                in.close();
            }
        } finally {
            out.close();
        }

        assertEquals(1, new JavaClassBuilder().buildClasses(jar).size());
    }

    public void testMalformedEntryDoesNotDiscardArchive() throws IOException {

        File jar = File.createTempFile("malformed", ".jar");
        jar.deleteOnExit();

        JarOutputStream out = new JarOutputStream(new FileOutputStream(jar));
        try {
            // attribute name index 0 is invalid: fails with an unchecked
            // exception in the parser
            out.putNextEntry(new ZipEntry("Unchecked.class"));
            out.write(malformedClass(0, 0));
            out.putNextEntry(new ZipEntry("NegativeLength.class"));
            out.write(malformedClass(1, -1));
            out.putNextEntry(new ZipEntry("Good.class"));
            InputStream in = getClass().getResourceAsStream(
                    "/jdepend/framework/ExampleInterface.class");
            try {
                int b;
                while ((b = in.read()) != -1) {
                    out.write(b);
                }
            } finally {
                in.close();
            }
        } finally {
            out.close();
        }

        assertEquals(1, new JavaClassBuilder().buildClasses(jar).size());
    }

    public void testNegativeAttributeLength() {
        try {
            new ClassFileParser().parse(
                new java.io.ByteArrayInputStream(malformedClass(1, -1)));
            fail("Should raise IOException");
        } catch (IOException expected) {
            assertTrue(true);
        }
    }

    // a class file whose only attribute has the given name index and length
    private byte[] malformedClass(int nameIndex, int length)
            throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        java.io.DataOutputStream d = new java.io.DataOutputStream(bytes);
        d.writeInt(0xCAFEBABE);
        d.writeShort(0);
        d.writeShort(52);
        d.writeShort(2);          // constant pool: one UTF8 entry
        d.writeByte(1);
        d.writeUTF("x");
        d.writeShort(0);          // access flags
        d.writeShort(0);          // this class
        d.writeShort(0);          // super class
        d.writeShort(0);          // interfaces
        d.writeShort(0);          // fields
        d.writeShort(0);          // methods
        d.writeShort(1);          // attributes
        d.writeShort(nameIndex);
        d.writeInt(length);
        return bytes.toByteArray();
    }

    public void testModuleDescriptor() throws IOException {
        // compiled from: module sample { exports p; }
        InputStream in = getClass().getResourceAsStream("/data/module-info.bin");
        try {
            new ClassFileParser().parse(in);
        } finally {
            in.close();
        }
    }

    private void assertClassesExist(Collection classes) {
        assertTrue(classes.contains(new JavaClass(
                "jdepend.framework.ExampleAbstractClass")));
        assertTrue(classes.contains(new JavaClass(
                "jdepend.framework.ExampleInterface")));
        assertTrue(classes.contains(new JavaClass(
                "jdepend.framework.ExampleConcreteClass")));
    }
    
    private void assertInnerClassesExist(Collection classes) {
        assertTrue(classes.contains(new JavaClass(
                "jdepend.framework.ExampleConcreteClass$ExampleInnerClass")));
    }
}