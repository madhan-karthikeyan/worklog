package com.worklog.shared

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.serialization.SerializationException

// Fixed messages only. Parser/runtime exception text can contain private note/model output.
internal fun organisationFailure(error: Exception): String = when {
    error is TimeoutCancellationException -> "Local organisation took too long and stopped. Your note is saved. Try again later."
    error is CancellationException -> "Processing stopped. Your note is safe; retry when ready."
    error is SerializationException -> "The local model returned incomplete or invalid data. Your note is saved as Unorganised. Retry after checking the selected model."
    error is IllegalArgumentException -> "The suggestions did not pass the source and accuracy checks. Your note is saved as Unorganised. Retry when ready."
    error.message == "Could not load this GGUF model." -> "The local model could not be loaded. Choose a compatible GGUF model in Settings. Your note is saved."
    error.message == "Not enough memory for inference." -> "Not enough memory to run this model. Close other apps or choose a smaller model. Your note is saved."
    error.message == "Note and schema exceed the model context. Split the note explicitly." -> "This note exceeds the model's context limit. Shorten it and retry. Your original is saved as Unorganised."
    error.message == "Response exceeded the output limit. Your original note is safe." -> "The model generated too much text and could not finish. Try a shorter note. Your note is saved as Unorganised."
    else -> "Local model processing failed. Your note is saved as Unorganised. Check the selected model in Settings or retry."
}
