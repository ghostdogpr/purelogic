# Event Sourcing

`EventSourcing[Ev, S, Err]` enforces the **event sourcing pattern**: every state change must go through a `Transition` triggered by an event. This guarantees that state and emitted events are always in sync.

It combines [`State`](state.md) and [`Writer`](writer.md) under the hood, but restricts access so that you can only modify state by writing events through transitions.

::: tip Blog post
For a detailed walkthrough with motivations and design rationale, see [Event Sourcing with PureLogic](https://blog.pierre-ricadat.com/event-sourcing-with-purelogic/).
:::

## Defining a transition

A `Transition[Ev, S, Err]` defines how an event modifies the state, potentially failing with an error:

```scala
import purelogic.*

case class Account(balance: Int)

enum AccountEvent {
  case Deposited(amount: Int)
  case Withdrawn(amount: Int)
}

given EventSourcing.Transition[AccountEvent, Account, String] with {
  def run(ev: AccountEvent) =
    ev match {
      case AccountEvent.Deposited(amount) =>
        update(a => Account(a.balance + amount))
      case AccountEvent.Withdrawn(amount) =>
        ensure(get.balance >= amount, "Insufficient balance")
        update(a => Account(a.balance - amount))
    }
}
```

For reliable replay, base each transition on the event and current state. Read clocks or generate random values before recording an event, and include any values the transition needs in that event. Optional compiler checks for transition dependencies are explained in [Capture checking](capture-checking.md#event-sourcing-transitions).

## Writing events

`writeEvent` applies the transition to update the state, then records the event. If the transition fails, the event is **not** recorded, and any change the transition made to the state is undone:

```scala
type Program[A] = EventSourcingLogic[Config, AccountEvent, Account, String, A]

def deposit(amount: Int): Program[Unit] = {
  ensure(amount <= read(_.maxDeposit), "Amount exceeds maximum deposit")
  writeEvent(AccountEvent.Deposited(amount))
}

def withdraw(amount: Int): Program[Unit] = {
  ensure(amount <= read(_.maxWithdrawal), "Amount exceeds maximum withdrawal")
  writeEvent(AccountEvent.Withdrawn(amount))
}
```

Notice how the domain logic receives exactly the capabilities it needs: configuration access via `Reader`, read-only state inspection via `StateReader`, error handling via `Abort`, and the `EventSourcing` capability for writing events. Direct state mutation is **not available**.

## Replaying events

`replayEvents` rebuilds state from a persisted event log by applying transitions **without** recording events in the writer. This is useful for rehydrating state from storage:

```scala
def loadAndProcess(savedEvents: Vector[AccountEvent]): Program[Unit] = {
  replayEvents(savedEvents)
  deposit(100)
}
```

If a transition fails, the replay stops and the changes that transition made to the state are undone.

## Recovering from errors

The [recovery functions](abort.md#recovery) of `Abort` work in event-sourced programs. When `recover` handles an error, it rolls back the events written by the block and the state changes they made. `recoverSome` does the same when its handler matches the error, and re-raises an unmatched error with the state and events as they were at the failure. `recoverKeepLog` and `recoverSomeKeepLog` keep both the events written by the block and the state those events produced:

```scala
def tryWithdraw(amount: Int): Program[Boolean] =
  recover {
    withdraw(amount)
    true
  }(_ => false)
```

Recovery also rolls back any `Writer` or `State` in scope as described in [recovery](abort.md#recovery), such as those of a `Logic` program run inside the event-sourced program.

## The `EventSourcingLogic` type alias

Similar to `Logic`, PureLogic provides a type alias for event-sourced programs:

```scala
type EventSourcingLogic[R, Ev, S, Err, A] =
  (EventSourcing[Ev, S, Err], Reader[R], StateReader[S], Abort[Err]) ?=> A
```

Note that only `StateReader` (not `State`) is available, since state can only be changed through events.

## Running

### `Logic.runEventSourcing`

Runs an event-sourced program. Returns `Right((events, finalState, result))` on success, or `Left(error)` on failure:

```scala
val result: Either[String, (Vector[AccountEvent], Account, Unit)] =
  Logic.runEventSourcing(Account(100), config) {
    deposit(50)
    withdraw(30)
  }
// Right((Vector(Deposited(50), Withdrawn(30)), Account(120), ()))
```

### `Logic.runEventSourcingInfallible`

If your program cannot fail, use this to avoid the `Either` wrapper:

```scala
val (events, finalState, result) =
  Logic.runEventSourcingInfallible(Account(100), config) {
    myInfallibleProgram
  }
```

## Polymorphic transitions

You can define different transitions for **subtypes** of your event type. `writeEvent` accepts any `Ev1 <: Ev`, so each event subtype can have its own dedicated `Transition`. `replayEvents`, however, still requires a `Transition[Ev, S, Err]` for the base event type, so replaying a persisted `Vector[Ev]` also needs a base transition.

::: warning
This works with `sealed trait` hierarchies but not with `enum`, because Scala widens enum cases to the parent type by default.
:::

```scala
sealed trait AccountEvent
object AccountEvent {
  case class Deposited(amount: Int) extends AccountEvent
  case class Withdrawn(amount: Int) extends AccountEvent
}

given EventSourcing.Transition[AccountEvent.Deposited, Account, String] with {
  def run(ev: AccountEvent.Deposited) =
    update(a => Account(a.balance + ev.amount))
}

given EventSourcing.Transition[AccountEvent.Withdrawn, Account, String] with {
  def run(ev: AccountEvent.Withdrawn) = {
    ensure(get.balance >= ev.amount, "Insufficient balance")
    update(a => Account(a.balance - ev.amount))
  }
}
```
