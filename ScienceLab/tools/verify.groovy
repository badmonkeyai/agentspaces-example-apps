// Copyright 2026 Bad Monkey, Inc. Apache-2.0.
// Execute the actual notebook cells in four isolated JVMs over loopback TCP.
import ai.badmonkey.agentspaces.groovy.console.*
import java.nio.file.*
import java.util.concurrent.TimeUnit

def root = Path.of(args[0]).toAbsolutePath()
def target = root.resolve('target')
Files.createDirectories(target)
def manifest = ConsoleProject.read(root.resolve('project.json')).manifest
assert manifest.notebooks.size() == 4
assert manifest.notebooks.count { it.document.layout.language == 'clojure' } == 2
// Reserve four distinct ephemeral ports, then release them just before starting the peers.
def sockets = (0..<4).collect { new ServerSocket(0, 1, InetAddress.getByName('127.0.0.1')) }
def ports = sockets.collect { it.localPort }
sockets.each { it.close() }
def server = new NotebookServer()
def inspect = { session, source, language = 'groovy' ->
    session.evaluate(WorkspaceStore.block('code','Verify',source) + [language:language]).get(20, TimeUnit.SECONDS)
}
try {
    manifest.notebooks.eachWithIndex { entry, i ->
        def config = WorkspaceStore.JSON.readValue(WorkspaceStore.JSON.writeValueAsBytes(entry.configuration), Map)
        config.agentspaces.bind = "127.0.0.1:${ports[i]}".toString()
        config.agentspaces.groups[0].seeds = i ? ["127.0.0.1:${ports[0]}".toString()] : []
        def file = target.resolve("check-${i}.yaml")
        Files.writeString(file, WorkspaceStore.JSON.writeValueAsString(config))
        println "RUN ${entry.document.title}"
        server.run(entry.document as Map, file)
    }
    def data=server.sessions[0], features=server.sessions[1], model=server.sessions[2], report=server.sessions[3]
    assert inspect(data, 'readings.size()') == 120
    assert inspect(features, '(count features)', 'clojure') == 114
    def metrics = inspect(model, 'metrics', 'clojure')
    assert metrics.trainingRows == 76 && metrics.holdoutRows == 38
    assert metrics.rmseKwh > 0 && metrics.rmseKwh < metrics.baselineRmseKwh
    assert Math.abs(metrics.slope - 1.8d) < 0.1d
    def summary = inspect(report, 'reportSummary')
    assert summary.featureRows == 114
    assert summary.assetIssuer != summary.modelIssuer
    assert summary.scenarios.size() == 3
    assert summary.scenarios*.predictedKwh == summary.scenarios*.predictedKwh.sort(false)
    // The report genuinely calls the remote model and matches the response ID.
    assert summary.scenarios*.requestId.toSet().size() == 3
    def pub = report.metadata.publications.find { it.kind == 'app' && it.state == 'active' }
    assert pub != null
    String url = pub.url
    String html = new URL(url as String).text
    assert html.contains('ScienceLab') && html.contains('data:image/png;base64,')
    Files.writeString(target.resolve('science-lab-report.html'), html)
    // Domain validation returns an explicit status; it cannot masquerade as a valid zero prediction.
    def invalid = inspect(report, '''
def r = console.request('sciencelab', modelCard, new sciencelab.Predict(UUID.randomUUID().toString(), 999d), sciencelab.Prediction, java.time.Duration.ofSeconds(5))
assert r.present
r.get().status()
''')
    assert invalid == 'outside-domain'
    // Retraining replaces browsable evidence instead of appending duplicates.
    def train = manifest.notebooks[2].document.blocks.find { it.title == 'Fit OLS and evaluate the untouched holdout' }
    model.evaluate(train).get(30, TimeUnit.SECONDS)
    assert inspect(model, '(count (.readAll eval-lane (Template/of Evaluation) 200))', 'clojure') == 38
    // A changed upstream revision is detected rather than silently mixing a new dataset with an old fit.
    def featurePublish = manifest.notebooks[1].document.blocks.find { it.role == 'publish' }
    def revised = features.evaluate(featurePublish).get(20, TimeUnit.SECONDS)
    inspect(report, """
ai.badmonkey.agentspaces.groovy.console.ReadinessExamples.awaitAvailable('new feature revision', java.time.Duration.ofSeconds(15)) {
    group('sciencelab').discovery().find(ai.badmonkey.agentspaces.api.ad.AssetCard) { it.asset() == 'science-features' && it.access().requestTagValue == '${revised.revision}' }.find()
}
""")
    def assembly = manifest.notebooks[3].document.blocks.find { it.title == 'Discover, query and call the remote model' }
    boolean rejected = false
    try { report.evaluate(assembly).get(30, TimeUnit.SECONDS) }
    catch (java.util.concurrent.ExecutionException e) { rejected = e.cause.message.contains('Feature revision changed') }
    assert rejected
    WorkspaceStore.JSON.writerWithDefaultPrettyPrinter().writeValue(target.resolve('verification.json').toFile(),
        [result:'passed', workers:4, metrics:metrics, report:summary,
         checks:['real TCP handoffs','remote inference','invalid input status','evaluation replacement','stale feature revision rejected']])
    println "PASS ScienceLab: ${metrics.trainingRows} train / ${metrics.holdoutRows} holdout; RMSE ${metrics.rmseKwh} vs baseline ${metrics.baselineRmseKwh}"
    println "Report: ${target.resolve('science-lab-report.html')}"
} finally { server.close() }
