import ai.badmonkey.agentspaces.api.ad.ModelCard
import ai.badmonkey.agentspaces.api.ad.AssetCard
import ai.badmonkey.agentspaces.groovy.console.publication.PublicationProtocol.*
import ai.badmonkey.agentspaces.groovy.console.ReadinessExamples
import groovy.json.JsonSlurper
import sciencelab.Predict
import sciencelab.Prediction
import java.time.Duration
lab = group('sciencelab')
modelCard = ReadinessExamples.awaitAvailable('ScienceLab model: run Model Publish', Duration.ofSeconds(10)) {
    def cards = lab.discovery().find(ModelCard) { it.name() == 'science-energy-ols' }
    if (cards.size() > 1) throw new IllegalStateException('Multiple model providers: stop the extra suite')
    cards.find()
}
featureCard = ReadinessExamples.awaitAvailable('ScienceLab features: run Features Publish', Duration.ofSeconds(10)) {
    def cards = lab.discovery().find(AssetCard) { it.asset() == 'science-features' }
    if (cards.size() > 1) throw new IllegalStateException('Multiple feature providers: stop the extra suite')
    cards.find()
}
// The readings card describes the dataset (its size and seed) for the report's lead.
readingsCard = ReadinessExamples.awaitAvailable('ScienceLab data: run Data Publish', Duration.ofSeconds(10)) {
    def cards = lab.discovery().find(AssetCard) { it.asset() == 'science-readings' }
    if (cards.size() > 1) throw new IllegalStateException('Multiple raw providers: stop the extra suite')
    cards.find()
}
def dataReply = console.request('sciencelab', featureCard,
    new DatasetQuery(UUID.randomUUID().toString(), featureCard.asset()), DatasetReply, Duration.ofSeconds(5))
if (dataReply.empty) throw new IllegalStateException('Feature reply timed out; inspect Publish and retry')
reportRows = new JsonSlurper().parseText(dataReply.get().rowsJson())
if (dataReply.get().revision() != modelCard.evals().get('featureRevision'))
    throw new IllegalStateException('Feature revision changed after training; rerun Model, then Report')
// These requests cross the space to the Clojure notebook's managed model provider.
scenarios = [18d, 24d, 30d].collect { temperature ->
    String id = UUID.randomUUID().toString()
    def response = console.request('sciencelab', modelCard, new Predict(id, temperature), Prediction, Duration.ofSeconds(5))
    if (response.empty) throw new IllegalStateException('Model reply timed out; rediscover before retrying')
    def result = response.get()
    if (result.requestId() != id || result.status() != 'ok') throw new IllegalStateException('Unexpected prediction reply')
    [temperatureC: temperature, predictedKwh: result.energy(), requestId: id]
}
reportSummary = [dataset: readingsCard.description(), featureRows: reportRows.size(), assetIssuer: featureCard.issuer().toString(),
    modelIssuer: modelCard.issuer().toString(), model: modelCard.name(), metrics: modelCard.evals(), scenarios: scenarios]
reportSummary
