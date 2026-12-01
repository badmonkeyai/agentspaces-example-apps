# A representative run

Written for: Java developers new to AgentSpaces who start with the petclinic fleet.

```
petclinic-fleet: a clinic that runs itself by choreography

front desk logged 4 visit requests; the clinic takes it from here

== the day's charts ==
  Bella  dr-song   09:00     @ ROUTINE   [seen, booked by scheduler-2]
    dx: healthy on annual exam, slightly overweight
    rx: diet plan and dental cleaning, recheck in six months
  Milo   dr-song   immediate @ URGENT    [seen, booked by scheduler]
    dx: early gastrointestinal infection
    rx: subcutaneous fluids and antibiotics, recheck in 48h
  Rocky  dr-song   immediate @ EMERGENCY [seen, booked by scheduler]
    dx: stable after collision; no fractures on X-ray
    rx: overnight observation, pain management, recheck in 24h
  Luna   dr-ruiz   09:30     @ ROUTINE   [seen, booked by scheduler]
    dx: healthy; due vaccinations administered
    rx: booster given, no follow-up needed

Every pet was requested, triaged, scheduled, and seen with no
coordinator: the nurse watched for requests, two schedulers for
triage, the vets for their own appointments. The space carried
the work from one to the next, and the booking log kept the two
schedulers on one slot book.
```

The emergency (`Rocky`, hit by a car) and the urgent case (`Milo`, not eating) both
went to the on-call vet at once; the two routine visits were split between the two
vets at scheduled slots. Nobody decided that centrally: the nurse's acuity and the
slot book did, each step an agent reacting to the space. Two schedulers booked, and
the slots still run 09:00, 09:30 with no gap and no repeat, because both folded the
same book. Which scheduler books which pet, and so which routine pet gets which vet,
depends on the order the triages are folded, so it can differ from run to run; the
diagnoses come from a canned table in the app, not from a model.
