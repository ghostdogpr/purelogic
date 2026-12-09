package purelogic

import scala.annotation.unchecked.uncheckedVariance
import scala.collection.mutable.ArrayBuffer

// Safe mode rejects `@uncheckedVariance` and the mutable log, so `Writer` is marked with `@caps.assumeSafe`.

/**
  * Accumulates values of type `W` during a computation.
  *
  * Useful for collecting events, audit logs, diagnostics, or any output that builds up as your logic runs.
  *
  * @tparam W
  *   the type of values to accumulate
  */
@caps.assumeSafe
@scala.annotation.implicitNotFound("This code" + MissingCapability.writer)
trait Writer[-W] extends scala.caps.ExclusiveCapability {

  /**
    * Appends a single value to the log.
    */
  def write(w: W): Unit

  /**
    * Appends multiple values to the log at once.
    */
  def writeAll(elems: IterableOnce[W]^): Unit

  /**
    * Clears all accumulated values.
    */
  def clear: Unit

  /**
    * An opaque handle to the log's contents at a point in time, produced by [[snapshot]] and consumed by [[rollback]].
    */
  type Snapshot

  /**
    * Captures the current contents of the log so they can be restored later with [[rollback]]. This is the primitive
    * that `recover` builds on; use it to implement custom recovery that resets writes to an earlier checkpoint.
    */
  def snapshot: Snapshot

  /**
    * Restores the log to the contents captured by an earlier [[snapshot]], discarding any writes made since. Values
    * accumulated before the snapshot are preserved.
    */
  def rollback(to: Snapshot): Unit

  /**
    * Runs a block in a nested scope, returning both the captured writes and the result. The captured writes are also
    * forwarded to the outer writer, even when the block aborts or throws. When an enclosing `recover` handles the
    * failure, it rolls them back, and `recoverKeepLog` keeps them.
    */
  def capture[A](body: Writer[W] ?=> A): (Vector[W @uncheckedVariance], A) = {
    val inner  = Writer.Log[W]()
    val result =
      try body(using inner)
      finally writeAll(inner.snapshot)
    (inner.snapshot, result)
  }
}

@caps.assumeSafe
object Writer {

  /**
    * Provides a `Writer[W]` and runs the body, returning a tuple of the accumulated values and the result.
    */
  def apply[W, A](body: Writer[W] ?=> A): (Vector[W], A) = {
    val writer = Log[W]()
    val result = body(using writer)
    (writer.snapshot, result)
  }

  // Every recover takes a snapshot, so a snapshot must not copy the log. `frozen` is shared with the snapshots, and
  // `pending` holds the writes made since the last one.
  final private class Log[W] extends Writer[W] {
    private var frozen  = Vector.empty[W]
    private val pending = ArrayBuffer[W]()

    def write(w: W): Unit                       = pending.addOne(w)
    def writeAll(elems: IterableOnce[W]^): Unit = pending.addAll(elems)
    def clear: Unit                             = rollback(Vector.empty)
    type Snapshot = Vector[W]
    def snapshot: Vector[W]           = {
      if (pending.nonEmpty) {
        frozen = frozen.appendedAll(pending)
        pending.clear()
      }
      frozen
    }
    def rollback(to: Vector[W]): Unit = {
      frozen = to
      pending.clear()
    }
  }

  /**
    * Appends a single value to the log.
    */
  inline def write[W](w: W)(using @scala.annotation.implicitNotFound("write" + MissingCapability.writer) writer: Writer[W]): Unit = writer.write(w)

  /**
    * Appends multiple values to the log at once.
    */
  def writeAll[W](elems: IterableOnce[W]^)(using @scala.annotation.implicitNotFound("writeAll" + MissingCapability.writer) writer: Writer[W]): Unit =
    writer.writeAll(elems)

  /**
    * Clears all accumulated values.
    */
  inline def clear[W](using @scala.annotation.implicitNotFound("clear" + MissingCapability.writer) writer: Writer[W]): Unit = writer.clear

  /**
    * Runs a block in a nested scope, returning both the captured writes and the result. The captured writes are also
    * forwarded to the outer writer.
    */
  inline def capture[W, A](inline body: Writer[W] ?=> A)(
    using @scala.annotation.implicitNotFound("capture" + MissingCapability.writer) writer: Writer[W]
  ): (Vector[W], A) = writer.capture(body)

  /**
    * Captures the current contents of the log so they can be restored later with [[rollback]].
    */
  inline def snapshot[W](using @scala.annotation.implicitNotFound("snapshot" + MissingCapability.writer) writer: Writer[W]): writer.Snapshot =
    writer.snapshot

  /**
    * Restores the log to the contents captured by an earlier [[snapshot]], discarding any writes made since.
    */
  inline def rollback[W](using @scala.annotation.implicitNotFound("rollback" + MissingCapability.writer) writer: Writer[W])(
    to: writer.Snapshot
  ): Unit = writer.rollback(to)
}
