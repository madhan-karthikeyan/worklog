package com.worklog.shared
import kotlinx.serialization.encodeToString
internal val extractionGrammar = """space ::= [ \t\n\r]*
string ::= "\"" ([^"\\\x00-\x1f] | "\\" (["\\/bfnrt] | "u" [0-9a-fA-F]{4}))* "\"" space
root-schemaversion ::= "1" space
root-sourcerevisionid ::= string
activity-candidateindex ::= [0-9] space
activity-projectcandidateids-item ::= string
activity-projectcandidateids ::= "[" space (activity-projectcandidateids-item ("," space activity-projectcandidateids-item){0,2})? "]" space
activity-title ::= string | "null" space
activity-category ::= "null" space | "\"Development\"" space | "\"Research\"" space | "\"Analysis\"" space | "\"Meeting\"" space | "\"Documentation\"" space | "\"Learning\"" space | "\"Administration\"" space
activity-workstatus ::= "\"COMPLETED\"" space | "\"PLANNED\"" space | "\"ONGOING\"" space | "\"UNKNOWN\"" space
optionaltext ::= string | "null" space
activity-outcomekind ::= "\"OBSERVED\"" space | "\"REPORTED\"" space | "\"HYPOTHESIS\"" space | "\"UNKNOWN\"" space
literalmention-value ::= "{" space "\"quote\"" space ":" space string "}" space
literalmention ::= literalmention-value | "null" space
durationmention-value-qualifier ::= "\"EXACT\"" space | "\"APPROXIMATE\"" space | "\"UNCERTAIN\"" space
durationmention-value ::= "{" space "\"quote\"" space ":" space string "," space "\"qualifier\"" space ":" space durationmention-value-qualifier "}" space
durationmention ::= durationmention-value | "null" space
activity-tags ::= "[" space (string ("," space string){0,11})? "]" space
activity-uncertainties ::= "[" space (string ("," space string){0,7})? "]" space
activity-grounding-item-field ::= "\"projectCandidateIds\"" space | "\"title\"" space | "\"category\"" space | "\"workStatus\"" space | "\"workPerformed\"" space | "\"outputs\"" space | "\"outcome\"" space | "\"outcomeKind\"" space | "\"impact\"" space | "\"evidence\"" space | "\"decisions\"" space | "\"blockers\"" space | "\"nextSteps\"" space | "\"dateMention\"" space | "\"durationMention\"" space | "\"tags\"" space
activity-grounding-item ::= "{" space "\"field\"" space ":" space activity-grounding-item-field "," space "\"quote\"" space ":" space string "}" space
activity-grounding ::= "[" space (activity-grounding-item ("," space activity-grounding-item){0,39})? "]" space
activity ::= "{" space "\"candidateIndex\"" space ":" space activity-candidateindex "," space "\"projectCandidateIds\"" space ":" space activity-projectcandidateids "," space "\"title\"" space ":" space activity-title "," space "\"category\"" space ":" space activity-category "," space "\"workStatus\"" space ":" space activity-workstatus "," space "\"workPerformed\"" space ":" space optionaltext "," space "\"outputs\"" space ":" space optionaltext "," space "\"outcome\"" space ":" space optionaltext "," space "\"outcomeKind\"" space ":" space activity-outcomekind "," space "\"impact\"" space ":" space optionaltext "," space "\"evidence\"" space ":" space optionaltext "," space "\"decisions\"" space ":" space optionaltext "," space "\"blockers\"" space ":" space optionaltext "," space "\"nextSteps\"" space ":" space optionaltext "," space "\"dateMention\"" space ":" space literalmention "," space "\"durationMention\"" space ":" space durationmention "," space "\"tags\"" space ":" space activity-tags "," space "\"uncertainties\"" space ":" space activity-uncertainties "," space "\"grounding\"" space ":" space activity-grounding "}" space
root-activities ::= "[" space (activity ("," space activity){0,9})? "]" space
root ::= "{" space "\"schemaVersion\"" space ":" space root-schemaversion "," space "\"sourceRevisionId\"" space ":" space root-sourcerevisionid "," space "\"activities\"" space ":" space root-activities "}" space
"""

fun grammarFor(revision: RevisionRow, projects: List<ProjectRow>): String {
    fun literal(value: String) = worklogJson.encodeToString(worklogJson.encodeToString(value)) + " space"
    return extractionGrammar.lineSequence().map { line -> when {
        line.startsWith("root-sourcerevisionid ::=") -> "root-sourcerevisionid ::= " + literal(revision.id)
        line.startsWith("activity-projectcandidateids-item ::=") && projects.isNotEmpty() -> "activity-projectcandidateids-item ::= " + projects.joinToString(" | ") { literal(it.id) }
        line.startsWith("activity-projectcandidateids ::=") && projects.isEmpty() -> "activity-projectcandidateids ::= \"[\" space \"]\" space"
        else -> line
    } }.joinToString("\n")
}
