# AI Model Comparator

A Java application that compares multiple AI models on a set of questions and generates a performance report.

## Prerequisites

- Java 17+
- Maven 3.8+

## Project Structure

```
model-comparator/
├── pom.xml
├── config.json          # Model configs (API keys, endpoints)
├── questions.csv        # Test questions and expected answers
├── src/main/java/com/modelcomp/
│   ├── Main.java
│   ├── config/AppConfig.java
│   ├── model/
│   │   ├── ModelConfig.java
│   │   ├── TestCase.java
│   │   └── TestResult.java
│   ├── service/
│   │   ├── ModelCallerService.java
│   │   ├── EvaluatorService.java
│   │   ├── CsvService.java
│   │   └── ReportService.java
│   └── util/HttpUtil.java
└── output/
    ├── results.csv      # Generated after run
    └── report.html      # Generated after run
```

## Setup

1. **Edit `config.json`** with your real API keys and model endpoints.

2. **Edit `questions.csv`** to add your test questions and expected answers.

## Build

```bash
mvn clean package
```

## Run

From the `model-comparator` directory:

```bash
java -cp "target/model-comparator-1.0.0.jar:target/lib/*" com.modelcomp.Main
```

On Windows:

```cmd
java -cp "target\model-comparator-1.0.0.jar;target\lib\*" com.modelcomp.Main
```

## Output

After running, check the `output/` directory:

- `results.csv` — All results with scores and latency per model per question
- `report.html` — Visual HTML report with summary cards and scatter chart

## config.json Format

```json
{
  "models": [
    {
      "name": "GPT-4o",
      "api_url": "https://api.openai.com/v1/chat/completions",
      "api_key": "sk-...",
      "model_id": "gpt-4o"
    },
    {
      "name": "Claude 3.5",
      "api_url": "https://api.anthropic.com/v1/messages",
      "api_key": "sk-ant-...",
      "model_id": "claude-3-5-sonnet-20241022",
      "provider": "anthropic"
    }
  ],
  "evaluator": {
    "name": "Evaluator-GPT4o",
    "api_url": "https://api.openai.com/v1/chat/completions",
    "api_key": "sk-...",
    "model_id": "gpt-4o"
  }
}
```

- Set `"provider": "anthropic"` for Anthropic models. All others use OpenAI-compatible format.
- The evaluator uses a single batch call per model to score all answers (saves tokens).

## questions.csv Format

```csv
question,expected_answer
"Your question here","Expected answer here"
```

## Scoring

- Scores range from 0.0 to 1.0 (evaluated by the evaluator model)
- PASS threshold: score >= 0.7
- FAIL: score < 0.7
