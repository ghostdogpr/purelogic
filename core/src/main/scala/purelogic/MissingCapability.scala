package purelogic

import language.experimental.safe

// The messages the compiler shows when a capability is missing. The type of each capability prefixes them with
// "This code", and each operation prefixes them with its own name. Each message names the least powerful capability
// first. `${S}` and the other variables are the type parameters of the annotated type or method, so every user of a
// message must name its type parameters the same way.
private[purelogic] object MissingCapability {
  inline val stateReader    =
    " needs a StateReader[${S}]. Add using StateReader[${S}] to the enclosing function, or run the code inside State(initial) { ... }."
  inline val stateWriter    =
    " needs a StateWriter[${S}]. Add using StateWriter[${S}] to the enclosing function, or run the code inside State(initial) { ... }. An event-sourced program changes its state with writeEvent."
  inline val state          =
    " needs a State[${S}]. Add using State[${S}] to the enclosing function, or run the code inside State(initial) { ... }. An event-sourced program changes its state with writeEvent."
  inline val reader         =
    " needs a Reader[${R}]. Add using Reader[${R}] to the enclosing function, or run the code inside Reader(value) { ... }."
  inline val writer         =
    " needs a Writer[${W}]. Add using Writer[${W}] to the enclosing function, or run the code inside Writer { ... }. An event-sourced program records its events with writeEvent."
  inline val abort          =
    " needs an Abort[${E}]. Add using Abort[${E}] to the enclosing function, or run the code inside Abort { ... }."
  inline val abortThrowable =
    " needs an Abort[Throwable]. Add using Abort[Throwable] to the enclosing function, or run the code inside Abort { ... }."
  inline val eventSourcing  =
    " needs an EventSourcing[${Ev}, ${S}, ${Err}]. Add using EventSourcing[${Ev}, ${S}, ${Err}] to the enclosing function, or run the code inside Logic.runEventSourcing or EventSourcing { ... }."
}
