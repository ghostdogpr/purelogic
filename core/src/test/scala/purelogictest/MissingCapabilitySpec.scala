package purelogictest

import munit.Location

// Checks the compiler messages for a missing capability as code outside the purelogic package sees them, including
// that the compiler does not suggest imports of the library's internal givens. The library's operations name
// themselves in the message, and a function that only takes a capability gets the message of the capability's type.
class MissingCapabilitySpec extends munit.FunSuite {

  private def assertMessage(errors: String, message: String)(using Location): Unit = {
    assert(errors.contains(message), errors)
    assert(!errors.contains("The following import"), errors)
  }

  test("StateReader: get without a StateReader") {
    val errors = compileErrors("""
      import purelogic.*
      def program: Int = get[Int]
    """)
    assertMessage(
      errors,
      "get needs a StateReader[Int]. Add using StateReader[Int] to the enclosing function, or run the code inside State(initial) { ... }."
    )
  }

  test("StateReader: a function that takes a StateReader") {
    val errors = compileErrors("""
      import purelogic.*
      def helper(using StateReader[Int]): Int = 1
      def program: Int = helper
    """)
    assertMessage(
      errors,
      "This code needs a StateReader[Int]. Add using StateReader[Int] to the enclosing function, or run the code inside State(initial) { ... }."
    )
  }

  test("StateWriter: set without a StateWriter") {
    val errors = compileErrors("""
      import purelogic.*
      def program(using StateReader[Int]): Unit = set(1)
    """)
    assertMessage(
      errors,
      "set needs a StateWriter[Int]. Add using StateWriter[Int] to the enclosing function, or run the code inside State(initial) { ... }. An event-sourced program changes its state with writeEvent."
    )
  }

  test("StateWriter: a function that takes a StateWriter") {
    val errors = compileErrors("""
      import purelogic.*
      def helper(using StateWriter[Int]): Unit = ()
      def program(using StateReader[Int]): Unit = helper
    """)
    assertMessage(
      errors,
      "This code needs a StateWriter[Int]. Add using StateWriter[Int] to the enclosing function, or run the code inside State(initial) { ... }. An event-sourced program changes its state with writeEvent."
    )
  }

  test("State: update without a State") {
    val errors = compileErrors("""
      import purelogic.*
      def program(using StateReader[Int], Abort[String]): Unit = update[Int](_ + 1)
    """)
    assertMessage(
      errors,
      "update needs a State[Int]. Add using State[Int] to the enclosing function, or run the code inside State(initial) { ... }. An event-sourced program changes its state with writeEvent."
    )
  }

  test("State: a function that takes a State") {
    val errors = compileErrors("""
      import purelogic.*
      def helper(using State[Int]): Unit = ()
      def program(using StateReader[Int]): Unit = helper
    """)
    assertMessage(
      errors,
      "This code needs a State[Int]. Add using State[Int] to the enclosing function, or run the code inside State(initial) { ... }. An event-sourced program changes its state with writeEvent."
    )
  }

  test("Reader: read without a Reader") {
    val errors = compileErrors("""
      import purelogic.*
      def program: Int = read[Int]
    """)
    assertMessage(
      errors,
      "read needs a Reader[Int]. Add using Reader[Int] to the enclosing function, or run the code inside Reader(value) { ... }."
    )
  }

  test("Reader: a function that takes a Reader") {
    val errors = compileErrors("""
      import purelogic.*
      def helper(using Reader[Int]): Int = 1
      def program: Int = helper
    """)
    assertMessage(
      errors,
      "This code needs a Reader[Int]. Add using Reader[Int] to the enclosing function, or run the code inside Reader(value) { ... }."
    )
  }

  test("Writer: write without a Writer") {
    val errors = compileErrors("""
      import purelogic.*
      def program: Unit = write("log")
    """)
    assertMessage(
      errors,
      "write needs a Writer[String]. Add using Writer[String] to the enclosing function, or run the code inside Writer { ... }. An event-sourced program records its events with writeEvent."
    )
  }

  test("Writer: a function that takes a Writer") {
    val errors = compileErrors("""
      import purelogic.*
      def helper(using Writer[String]): Unit = ()
      def program: Unit = helper
    """)
    assertMessage(
      errors,
      "This code needs a Writer[String]. Add using Writer[String] to the enclosing function, or run the code inside Writer { ... }. An event-sourced program records its events with writeEvent."
    )
  }

  test("Abort: fail without an Abort") {
    val errors = compileErrors("""
      import purelogic.*
      def program(using Abort[Int]): Unit = fail("error")
    """)
    assertMessage(
      errors,
      "fail needs an Abort[String]. Add using Abort[String] to the enclosing function, or run the code inside Abort { ... }."
    )
  }

  test("Abort: orFail without an Abort") {
    val errors = compileErrors("""
      import purelogic.*
      import purelogic.syntax.*
      def program: Int = Left[String, Int]("error").orFail
    """)
    assertMessage(
      errors,
      "orFail needs an Abort[String]. Add using Abort[String] to the enclosing function, or run the code inside Abort { ... }."
    )
  }

  test("Abort: attempt without an Abort[Throwable]") {
    val errors = compileErrors("""
      import purelogic.*
      def program(using Abort[String]): Int = attempt(1)
    """)
    assertMessage(
      errors,
      "attempt needs an Abort[Throwable]. Add using Abort[Throwable] to the enclosing function, or run the code inside Abort { ... }."
    )
  }

  test("Abort: a function that takes an Abort") {
    val errors = compileErrors("""
      import purelogic.*
      def helper(using Abort[String]): Unit = ()
      def program(using Abort[Int]): Unit = helper
    """)
    assertMessage(
      errors,
      "This code needs an Abort[String]. Add using Abort[String] to the enclosing function, or run the code inside Abort { ... }."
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
      "writeEvent needs an EventSourcing[String, Int, String]. Add using EventSourcing[String, Int, String] to the enclosing function, or run the code inside Logic.runEventSourcing or EventSourcing { ... }."
    )
  }

  test("EventSourcing: replayEvents without an EventSourcing") {
    val errors = compileErrors("""
      import purelogic.*
      given Transition[String, Int, String] with {
        def run(ev: String) = update[Int](_ + 1)
      }
      def program(using Abort[String]): Unit = replayEvents[String, Int, String](Vector("event"))
    """)
    assertMessage(
      errors,
      "replayEvents needs an EventSourcing[String, Int, String]. Add using EventSourcing[String, Int, String] to the enclosing function, or run the code inside Logic.runEventSourcing or EventSourcing { ... }."
    )
  }

  test("EventSourcing: a function that takes an EventSourcing") {
    val errors = compileErrors("""
      import purelogic.*
      def helper(using EventSourcing[String, Int, String]): Unit = ()
      def program: Unit = helper
    """)
    assertMessage(
      errors,
      "This code needs an EventSourcing[String, Int, String]. Add using EventSourcing[String, Int, String] to the enclosing function, or run the code inside Logic.runEventSourcing or EventSourcing { ... }."
    )
  }
}
