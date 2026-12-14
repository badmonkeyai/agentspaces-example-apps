;; Copyright 2026 Bad Monkey, Inc.
;;
;; Licensed under the Apache License, Version 2.0 (the "License");
;; you may not use this file except in compliance with the License.
;; You may obtain a copy of the License at
;;
;;      https://www.apache.org/licenses/LICENSE-2.0
;;
;; Unless required by applicable law or agreed to in writing, software
;; distributed under the License is distributed on an "AS IS" BASIS,
;; WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
;; See the License for the specific language governing permissions and
;; limitations under the License.

(ns modeldesk.tools
  "The model desk's tools, in Clojure: look an order up, open a ticket, issue a
  refund. The Micronaut application serves them on the fleet as card actions;
  the desk's model calls them. A refund is only written when the rule gate on
  this peer admits it: the amount, the approval and its single use are the
  gate's to judge, not this function's."
  (:import (ai.badmonkey.agentspaces.examples.modeldesk.wire Desk Desk$LookupOrder Desk$OrderFacts
                                                            Desk$OpenTicket Desk$Ticket
                                                            Desk$IssueRefund Desk$Refund)))

(defonce ^:private tickets (atom 0))

(defn lookup-order
  "The order's facts: what was paid, from the shop's book."
  [^Desk$LookupOrder ask]
  (let [paid (get Desk/ORDERS (.order ask) 100)]
    (Desk$OrderFacts. (.caseId ask) (.order ask) (long paid) "arrived damaged")))

(defn open-ticket
  "A ticket for the case."
  [^Desk$OpenTicket ask]
  (Desk$Ticket. (.caseId ask) (str "T-" (.caseId ask) "-" (swap! tickets inc))))

(defn issue-refund
  "The refund as asked; the rule gate decides whether it is written."
  [^Desk$IssueRefund ask]
  (Desk$Refund. (.caseId ask) (.order ask) (.amount ask) (.approval ask)))
