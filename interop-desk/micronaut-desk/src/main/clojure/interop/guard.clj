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

(ns interop.guard
  "The interop desk's guardrail, in Clojure: screens a draft answer before the
  desk sends it. It refuses a promise, redacts card numbers and email
  addresses, and reads the case's conversation from the fleet's session log
  (agentspaces.sessions) to say how much of it it saw. The Micronaut
  application serves it on the fleet; the desk, in the other JVM, calls it."
  (:require [agentspaces.sessions :as sessions]
            [clojure.string :as str])
  (:import (ai.badmonkey.agentspaces.examples.interop.wire Desk$Draft Desk$Verdict)))

(def ^:private card #"\b\d(?:[ -]?\d){12,15}\b")
(def ^:private email #"[\w.+-]+@[\w-]+(?:\.[\w-]+)+")
(def ^:private promises #{"guarantee" "promise"})
(def ^:private sync-wait-ms 5000)

(defn- read-turns
  "Reads the session's turns, waiting briefly for cross-space replication when
  the caller names an expected turn count (interop-desk review ID-08)."
  [conversations session expected]
  (let [log (sessions/log conversations)
        deadline (+ (System/nanoTime) (* sync-wait-ms 1000000))]
    (loop []
      (let [turns (count (sessions/messages log session))]
        (if (or (<= expected 0) (>= turns expected) (>= (System/nanoTime) deadline))
          turns
          (do
            (Thread/sleep 50)
            (recur)))))))

(defn screen
  "A Draft's Verdict: refuse a promise, else redact cards and emails, else pass."
  [^Desk$Draft draft conversations]
  (let [text (.text draft)
        turns (read-turns conversations (.session draft) (.expectedTurns draft))
        promised (some #(when (str/includes? (str/lower-case text) %) %) promises)]
    (if promised
      (Desk$Verdict. (.caseId draft) "A colleague will confirm the details with you shortly." "refuse"
                     (str "the draft made a promise (" promised "); read " turns " turns"))
      (let [redacted (-> text (str/replace card "[card]") (str/replace email "[email]"))]
        (Desk$Verdict. (.caseId draft) redacted (if (= redacted text) "pass" "redact")
                       (str "screened against " turns " turns of " (.session draft)))))))
