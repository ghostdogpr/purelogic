package purelogictest

import munit.Location

// Checks the compiler messages for a missing capability as code outside the purelogic package sees them, including
// that the compiler does not suggest imports of the library's internal givens.
class MissingCapabilitySpec extends munit.FunSuite {

  private def assertMessage(errors: String, message: String)(using Location): Unit = {
    assert(errors.contains(message), errors)
    assert(!errors.contains("The following import"), errors)
  }

  test("State: update without a State") {
    val errors = compileErrors("""
      import purelogic.*
      def program(using StateReader[Int], Abort[String]): Unit = update[Int](_ + 1)
    """)
    assertMessage(
      errors,
      "This code needs a State[Int] capability to change the state. Run it inside State(initial) { ... } or Logic.run, or add State[Int] to the enclosing function's using clause or context function type. A StateReader can only read the state, and an event-sourced program changes its state with writeEvent"
    )
  }

  test("StateReader: get without a StateReader") {
    val errors = compileErrors("""
      import purelogic.*
      def program: Int = get[Int]
    """)
    assertMessage(
      errors,
      "This code needs a StateReader[Int] capability to read the state. Run it inside State(initial) { ... } or Logic.run, or add State[Int] or StateReader[Int] to the enclosing function's using clause or context function type"
    )
  }

  test("StateWriter: set without a StateWriter") {
    val errors = compileErrors("""
      import purelogic.*
      def program(using StateReader[Int]): Unit = set(1)
    """)
    assertMessage(
      errors,
      "This code needs a StateWriter[Int] capability to set the state. Run it inside State(initial) { ... } or Logic.run, or add State[Int] or StateWriter[Int] to the enclosing function's using clause or context function type. An event-sourced program changes its state with writeEvent"
    )
  }

  test("Reader: read without a Reader") {
    val errors = compileErrors("""
      import purelogic.*
      def program: Int = read[Int]
    """)
    assertMessage(
      errors,
      "This code needs a Reader[Int] capability to read a value of type Int. Run it inside Reader(value) { ... } or Logic.run, or add Reader[Int] to the enclosing function's using clause or context function type"
    )
  }

  test("Writer: write without a Writer") {
    val errors = compileErrors("""
      import purelogic.*
      def program: Unit = write("log")
    """)
    assertMessage(
      errors,
      "This code needs a Writer[String] capability to write values of type String. Run it inside Writer { ... } or Logic.run, or add Writer[String] to the enclosing function's using clause or context function type. An event-sourced program records its events with writeEvent"
    )
  }

  test("Abort: fail without an Abort") {
    val errors = compileErrors("""
      import purelogic.*
      def program(using Abort[Int]): Unit = Abort.fail("error")
    """)
    assertMessage(
      errors,
      "This code needs an Abort[String] capability to fail with an error of type String. Run it inside Abort { ... } or Logic.run, or add Abort[String] to the enclosing function's using clause or context function type"
    )
  }

  test("EventSourcing: writeEvent without an EventSourcing") {
    val errors = compileErrors("""
      import purelogic.*
      given Transition[String, Int, String] with {
        def run(ev: String) = update[Int](_ + 1)
      }
      def program(using Abort[String]): Unit = writeEvent[String, String, Int, String]("event")
    """)
    assertMessage(
      errors,
      "This code needs an EventSourcing[String, Int, String] capability to write events. Run it inside Logic.runEventSourcing or EventSourcing { ... }, or add EventSourcing[String, Int, String] to the enclosing function's using clause or context function type"
    )
  }
}
