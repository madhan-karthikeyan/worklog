package com.worklog.shared
internal val EXTRACTION_SCHEMA = """{
  "${'$'}schema": "https://json-schema.org/draft/2020-12/schema",
  "${'$'}id": "urn:worklog:extraction:1",
  "title": "Worklog unapproved extraction candidate — review draft",
  "type": "object",
  "additionalProperties": false,
  "required": ["schemaVersion", "sourceRevisionId", "activities"],
  "properties": {
    "schemaVersion": { "const": 1 },
    "sourceRevisionId": { "type": "string", "format": "uuid" },
    "activities": {
      "type": "array", "maxItems": 10,
      "items": { "${'$'}ref": "#/${'$'}defs/activity" }
    }
  },
  "${'$'}defs": {
    "optionalText": { "type": ["string", "null"], "minLength": 1, "maxLength": 4000 },
    "literalMention": {
      "type": ["object", "null"],
      "additionalProperties": false,
      "required": ["quote"],
      "properties": { "quote": { "type": "string", "minLength": 1, "maxLength": 500 } }
    },
    "durationMention": {
      "type": ["object", "null"],
      "additionalProperties": false,
      "required": ["quote", "qualifier"],
      "properties": {
        "quote": { "type": "string", "minLength": 1, "maxLength": 500 },
        "qualifier": { "enum": ["EXACT", "APPROXIMATE", "UNCERTAIN"] }
      }
    },
    "activity": {
      "type": "object",
      "additionalProperties": false,
      "required": [
        "candidateIndex", "projectCandidateIds", "title", "category", "workStatus", "workPerformed",
        "outputs", "outcome", "outcomeKind", "impact", "evidence", "decisions", "blockers",
        "nextSteps", "dateMention", "durationMention", "tags", "uncertainties", "grounding"
      ],
      "properties": {
        "candidateIndex": { "type": "integer", "minimum": 0, "maximum": 9 },
        "projectCandidateIds": {
          "type": "array", "maxItems": 3, "uniqueItems": true,
          "items": { "type": "string", "format": "uuid" }
        },
        "title": { "type": ["string", "null"], "minLength": 1, "maxLength": 120 },
        "category": { "enum": [null, "Development", "Research", "Analysis", "Meeting", "Documentation", "Learning", "Administration"] },
        "workStatus": { "enum": ["COMPLETED", "PLANNED", "ONGOING", "UNKNOWN"] },
        "workPerformed": { "${'$'}ref": "#/${'$'}defs/optionalText" },
        "outputs": { "${'$'}ref": "#/${'$'}defs/optionalText" },
        "outcome": { "${'$'}ref": "#/${'$'}defs/optionalText" },
        "outcomeKind": { "enum": ["OBSERVED", "REPORTED", "HYPOTHESIS", "UNKNOWN"] },
        "impact": { "${'$'}ref": "#/${'$'}defs/optionalText" },
        "evidence": { "${'$'}ref": "#/${'$'}defs/optionalText" },
        "decisions": { "${'$'}ref": "#/${'$'}defs/optionalText" },
        "blockers": { "${'$'}ref": "#/${'$'}defs/optionalText" },
        "nextSteps": { "${'$'}ref": "#/${'$'}defs/optionalText" },
        "dateMention": { "${'$'}ref": "#/${'$'}defs/literalMention" },
        "durationMention": { "${'$'}ref": "#/${'$'}defs/durationMention" },
        "tags": {
          "type": "array", "maxItems": 12, "uniqueItems": true,
          "items": { "type": "string", "minLength": 1, "maxLength": 64 }
        },
        "uncertainties": {
          "type": "array", "maxItems": 8,
          "items": { "type": "string", "minLength": 1, "maxLength": 500 }
        },
        "grounding": {
          "type": "array", "maxItems": 40,
          "items": {
            "type": "object", "additionalProperties": false,
            "required": ["field", "quote"],
            "properties": {
              "field": { "enum": ["projectCandidateIds", "title", "category", "workStatus", "workPerformed", "outputs", "outcome", "outcomeKind", "impact", "evidence", "decisions", "blockers", "nextSteps", "dateMention", "durationMention", "tags"] },
              "quote": { "type": "string", "minLength": 1, "maxLength": 1000 }
            }
          }
        }
      }
    }
  }
}
"""
