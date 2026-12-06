package purelogictest

// This file is compiled in safe mode, where code can only call code marked safe. It calls the public API the way user
// code compiled with -language:experimental.safe would, so it stops compiling if part of that API is not marked safe.
import language.experimental.safe

import purelogic.*
import purelogic.EventSourcing.Transition
import purelogic.syntax.*

object SafePrograms {
  case class Config(step: Int, limit: Int)
  case class Counter(value: Int)

  enum CounterEvent {
    case Incremented
  }

  given Transition[CounterEvent, Counter, String] with {
    def run(ev: CounterEvent) = ev match {
      case CounterEvent.Incremented =>
        ensure(get[Counter].value < 2, "too high")
        update(c => c.copy(value = c.value + 1))
    }
  }

  def operators: (Vector[String], Either[String, (Int, Int)]) =
    Logic.run(0, Config(step = 2, limit = 10)) {
      val step          = read(_.step)
      update(_ + step)
      set(get + read[Config].step)
      write("set")
      writeAll(List("a", "b"))
      val (captured, _) = capture(write("captured"))
      clear
      write(s"captured ${captured.size}")
      val old           = getAndSet(10)
      val doubled       = updateAndGet(_ * 2)
      val prior         = getAndUpdate(_ - 1)
      val half          = modify(s => (s / 2, s))
      localState(_ + 100)(write(s"local ${get[Int]}"))
      focusState[Int, Int, Unit](identity)((_, a) => a)(update(_ + 1))
      local[Config, Unit](_.copy(step = 0))(write(s"step ${read(_.step)}"))
      focus[Config, Int, Unit](_.limit)(write(s"limit ${read[Int]}"))
      ensureNot(old < 0, "negative")
      ensure(doubled == 20, "not doubled")
      val fromOption    = extractOption(Some(prior), "empty")
      val fromEither    = extractEither(Right(half))
      val viaSyntax     = Option(1).orFail("empty") + Right[String, Int](1).orFail
      fromOption + fromEither + viaSyntax
    }

  def methods: (Vector[String], Either[String, (Int, Int)]) =
    Logic.run(0, 1)(useMethods)

  private def useMethods(using state: State[Int], writer: Writer[String], reader: Reader[Int], abort: Abort[String]): Int = {
    state.update(_ + reader.read)
    writer.write(s"state ${state.get}")
    abort.ensure(state.get == 1, "not one")
    reader.read(_ + state.get)
  }

  def recovery: (Vector[String], Either[String, (Int, Int)]) =
    Logic.run(0, ()) {
      val a = recover {
        set(1)
        write("rolled back")
        fail("a")
      }(_ => 1)
      val b = recoverKeepLog {
        write("kept")
        fail("b")
      }(_ => 2)
      val c = recoverSome {
        fail("c")
      } { case "c" => 3 }
      val d = recoverSomeKeepLog {
        fail("d")
      } { case "d" => 4 }
      a + b + c + d
    }

  def throwing: Either[Throwable, Int] =
    Abort {
      attempt(1) + extractTry(scala.util.Success(1)) + scala.util.Success(1).orFail
    }

  def runners: (Int, (Vector[String], Int)) =
    State(1) {
      Writer {
        Reader(2) {
          write("hello")
          Logic.simulateWith[String, Int, Unit, Nothing, Int](5, ())(get + 1) + read[Int] + get[Int]
        }
      }
    }

  def eventSourcing: Either[String, (Vector[CounterEvent], Counter, Int)] =
    Logic.runEventSourcing(Counter(0), ()) {
      replayEvents(List(CounterEvent.Incremented))
      writeEvent(CounterEvent.Incremented)
      recover(writeEvent(CounterEvent.Incremented))(_ => ())
      get[Counter].value
    }
}
