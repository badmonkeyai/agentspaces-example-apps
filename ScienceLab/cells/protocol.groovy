// Copyright 2026 Bad Monkey, Inc. Apache-2.0.
// A small shared wire contract, compiled independently in every notebook worker.
package sciencelab
record Reading(int hour, double temperature, double energy, String quality) {}
record Feature(int hour, double temperature, double energy, String split) {}
record Evaluation(int hour, double actual, double predicted, double residual) {}
record Predict(String requestId, double temperature) {}
record Prediction(String requestId, String model, double energy, String status) {}
