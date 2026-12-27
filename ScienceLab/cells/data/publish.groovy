console.publishAsset([name: 'science-readings', version: 'synthetic-v1', group: 'sciencelab',
    space: 'data', shape: 'sciencelab.reading.v1', schema: sciencelab.Reading,
    description: "${readings.size()} synthetic hourly readings from seed ${seed}, including ${readings.count { it.quality() != 'ok' }} labelled sensor faults".toString(),
    snapshot: readings, entrySpace: 'raw', entryType: sciencelab.Reading])
