package purelogictest

import java.io.File
import java.nio.file.{Files, Path}

import dotty.tools.dotc.Driver
import dotty.tools.dotc.reporting.StoreReporter
import munit.Location

// munit's `compileErrors` stops before capture checking, so these tests run the compiler themselves.
class CaptureCheckingSpec extends munit.FunSuite {

  private val classpath =
    List(classOf[purelogic.Logic.type], classOf[List[?]])
      .map(c => Path.of(c.getProtectionDomain.getCodeSource.getLocation.toURI))
      .mkString(File.pathSeparator)

  private def compile(code: String, options: String*): List[String] = {
    val source   = Files.createTempFile("CaptureChecking", ".scala")
    val reporter = StoreReporter(null, false)
    try {
      Files.writeString(source, s"import purelogic.*\n$code")
      Driver().process(Array("-classpath", classpath, "-Ystop-after:cc") ++ options :+ source.toString, reporter, null)
      reporter.allErrors.map(_.message)
    } finally Files.delete(source)
  }

  private def captureErrors(code: String): List[String] =
    compile(code, "-language:experimental.captureChecking")

  // The code must compile without capture checking, so that no other mistake in it can make the test pass.
  private def assertCaptureError(code: String)(using Location): Unit = {
    assertEquals(compile(code), Nil)
    assert(captureErrors(code).nonEmpty, "capture checking accepted the code")
  }

  test("A capability cannot escape its runner") {
    assertCaptureError("val leak = Reader(1) { () => read[Int] }")
    assertCaptureError("val leak = State(1) { () => get[Int] }")
    assertCaptureError("""val leak = Writer { () => write("late") }""")
    assertCaptureError("""val leak = Abort[String, () => Int] { () => fail("late") }""")
    assertCaptureError("val leak = Logic.run[Unit, String, Int, String, () => Int](1, ()) { () => get }")
    assertCaptureError("val leak = Logic.runEventSourcing[Unit, String, Int, String, () => Int](1, ()) { () => get }")
  }

  test("A capability cannot escape a nested block") {
    assertCaptureError("def leak(using r: Reader[Int]) = r.local[() => Int, Int](_ + 1) { () => read }")
    assertCaptureError("def leak(using r: Reader[Int]) = r.focus[String, () => String, Int](_.toString) { () => read }")
    assertCaptureError("def leak(using s: State[Int]) = s.local[() => Int](_ + 1) { () => get }")
    assertCaptureError("def leak(using s: State[(Int, String)]) = s.focus[Int, () => Int](_._1)((s, a) => (a, s._2)) { () => get }")
    assertCaptureError("""def leak(using w: Writer[String]) = w.capture[() => Unit] { () => write("late") }""")
    assertCaptureError("""def leak = recover[String, () => Int] { () => fail("late") }(_ => () => 1)""")
  }

  test("A capability cannot escape through an iterator") {
    def program(rows: String) = s"""val rows = Writer { List(1, 2).iterator.map { x => write("row"); x }$rows }"""
    assertCaptureError(program(""))
    assertEquals(captureErrors(program(".toVector")), Nil)
  }

  test("A transition cannot use a capability other than its State and Abort") {
    def transition(update: String) =
      s"""def program(using Reader[Int]) = {
         |  given Transition[Int, Int, String] with { def run(ev: Int) = $update }
         |  Logic.runEventSourcing[Unit, Int, Int, String, Unit](0, ())(writeEvent(1))
         |}""".stripMargin
    assertCaptureError(transition("update[Int](_ + ev + read[Int])"))
    assertEquals(captureErrors(transition("update[Int](_ + ev)")), Nil)
  }
}
