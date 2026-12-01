# The agents are annotations

Written for: Java developers who finished the petclinic fleet and read the code fleet next.

Coders are classes with a `@BidFunction` and a `@SpaceTake` on the AUCTION space (the
returned `CodeChange` completes the take; a copy goes to review through a `@SpaceRef`);
reviewers `@SpaceTake` changes. A coder told to die closes its own binding and throws
mid-take, so the binder never completes the take and the lease lapses.
