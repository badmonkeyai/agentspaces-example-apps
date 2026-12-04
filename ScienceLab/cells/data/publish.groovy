console.publishAsset([name: 'science-readings', version: 'synthetic-v1', group: 'sciencelab',
    space: 'data', shape: 'sciencelab.reading.v1', schema: sciencelab.Reading,
    description: '120 seeded synthetic hourly readings, including six labelled sensor faults',
    snapshot: readings, entrySpace: 'raw', entryType: sciencelab.Reading])
