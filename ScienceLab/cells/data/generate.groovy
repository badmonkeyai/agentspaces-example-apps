import sciencelab.Reading
import ai.badmonkey.agentspaces.api.space.Lease
import java.time.Duration
// Seeded synthetic observations. Neither utility data nor a forecast of real energy use.
seed = 42
random = new Random(seed)
readings = (0..<120).collect { hour ->
    double temperature = 20d + 8d * Math.sin(hour * Math.PI / 12d) + random.nextGaussian()
    double energy = 12d + 1.8d * temperature + 1.5d * random.nextGaussian()
    boolean fault = hour % 21 == 5
    new Reading(hour, fault ? 999d : temperature, energy, fault ? 'sensor-fault' : 'ok')
}
// Replace this demonstration's browsable snapshot, rather than accumulate rerun duplicates.
raw = group('sciencelab').space('raw')
raw.readAll(Template.of(Reading), 200).each { row ->
    def claim = raw.take(Template.of(Reading).where('hour', ai.badmonkey.agentspaces.api.space.Matchers.eq(row.hour())),
        Lease.of(Duration.ofSeconds(5)), Duration.ofMillis(100))
    if (claim.present) raw.complete(claim.get())
}
readings.each { raw.write(it, Lease.of(Duration.ofMinutes(20))) }
[rows: readings.size(), seed: seed, injectedFaults: readings.count { it.quality() != 'ok' },
 firstRows: readings.take(6).collect { [hour: it.hour(), temperature: it.temperature(), energy: it.energy(), quality: it.quality()] }]
