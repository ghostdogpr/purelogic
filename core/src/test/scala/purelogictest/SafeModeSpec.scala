package purelogictest

import SafePrograms.*

// Runs the programs of SafePrograms, which are compiled in safe mode, to check that they also behave as expected.
class SafeModeSpec extends munit.FunSuite {

  test("Safe mode: the operators of every capability") {
    assertEquals(operators, (Vector("captured 1", "local 119", "step 0", "limit 10"), Right((20, 31))))
  }

  test("Safe mode: the methods of the capabilities") {
    assertEquals(methods, (Vector("state 1"), Right((1, 2))))
  }

  test("Safe mode: recover and its variants") {
    assertEquals(recovery, (Vector("kept"), Right((0, 10))))
  }

  test("Safe mode: attempt, extractTry and orFail on Try") {
    assertEquals(throwing, Right(3))
  }

  test("Safe mode: State, Writer and Reader runners and simulateWith") {
    assertEquals(runners, (1, (Vector("hello"), 9)))
  }

  test("Safe mode: event sourcing with recover") {
    assertEquals(eventSourcing, Right((Vector(CounterEvent.Incremented), Counter(2), 2)))
  }
}
