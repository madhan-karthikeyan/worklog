#include <jni.h>
#include "llama.h"
#include <algorithm>
#include <atomic>
#include <mutex>
#include <memory>
#include <stdexcept>
#include <string>
#include <vector>

static std::mutex inference_mutex;
static std::atomic<bool> cancelled(false);
static void no_log(enum ggml_log_level, const char *, void *) {}
static bool abort_inference(void *) { return cancelled.load(); }
static std::string utf8(JNIEnv * env, jbyteArray input) {
    jsize n = env->GetArrayLength(input); std::string s(n, '\0');
    env->GetByteArrayRegion(input, 0, n, reinterpret_cast<jbyte *>(s.data())); return s;
}
extern "C" JNIEXPORT void JNICALL Java_com_worklog_shared_NativeLlama_cancel(JNIEnv *, jobject) { cancelled = true; }
extern "C" JNIEXPORT jbyteArray JNICALL Java_com_worklog_shared_NativeLlama_generate(JNIEnv * env, jobject, jbyteArray model_path, jbyteArray prompt_input, jbyteArray grammar_input) {
    std::lock_guard<std::mutex> guard(inference_mutex);
    cancelled = false;
    try {
        llama_log_set(no_log, nullptr); llama_backend_init();
        auto mp = llama_model_default_params(); mp.n_gpu_layers = 0;
        std::unique_ptr<llama_model, decltype(&llama_model_free)> model(llama_model_load_from_file(utf8(env, model_path).c_str(), mp), llama_model_free);
        if (!model) throw std::runtime_error("Could not load this GGUF model.");
        auto vocab = llama_model_get_vocab(model.get());
        std::string prompt = utf8(env, prompt_input);
        llama_chat_message message { "user", prompt.c_str() };
        const char * tmpl = llama_model_chat_template(model.get(), nullptr);
        int required = llama_chat_apply_template(tmpl, &message, 1, true, nullptr, 0);
        if (required <= 0) throw std::runtime_error("This model has no supported chat template.");
        std::vector<char> formatted(required + 1);
        llama_chat_apply_template(tmpl, &message, 1, true, formatted.data(), formatted.size());
        std::string chat(formatted.data(), required);
        // Qwen3's documented non-thinking prefix. Other instruction models use their own template.
        char architecture[128] = {};
        llama_model_meta_val_str(model.get(), "general.architecture", architecture, sizeof(architecture));
        if (std::string(architecture).find("qwen3") != std::string::npos && chat.find("<|im_start|>assistant") != std::string::npos) {
            if (chat.find("<think>", chat.rfind("<|im_start|>assistant")) == std::string::npos) chat += "<think>\n\n</think>\n\n";
            else if (chat.find("</think>", chat.rfind("<|im_start|>assistant")) == std::string::npos) chat += "\n</think>\n\n";
        }
        int n = -llama_tokenize(vocab, chat.c_str(), chat.size(), nullptr, 0, true, true);
        constexpr int context_size = 8192, max_output = 2048;
        if (n <= 0 || n + max_output >= context_size) throw std::runtime_error("Note and schema exceed the model context. Split the note explicitly.");
        std::vector<llama_token> tokens(n);
        if (llama_tokenize(vocab, chat.c_str(), chat.size(), tokens.data(), n, true, true) < 0) throw std::runtime_error("Tokenization failed.");
        auto cp = llama_context_default_params(); cp.n_ctx = context_size; cp.n_batch = 256; cp.n_ubatch = 128; cp.n_threads = 4; cp.n_threads_batch = 4; cp.abort_callback = abort_inference; cp.no_perf = true;
        std::unique_ptr<llama_context, decltype(&llama_free)> ctx(llama_init_from_model(model.get(), cp), llama_free);
        if (!ctx) throw std::runtime_error("Not enough memory for inference.");
        for (int start = 0; start < n; start += 256) {
            if (cancelled) throw std::runtime_error("Inference cancelled.");
            auto batch = llama_batch_get_one(tokens.data() + start, std::min(256, n - start));
            if (llama_decode(ctx.get(), batch) != 0) throw std::runtime_error("Prompt processing failed or was cancelled.");
        }
        std::unique_ptr<llama_sampler, decltype(&llama_sampler_free)> sampler(llama_sampler_chain_init(llama_sampler_chain_default_params()), llama_sampler_free);
        std::string grammar = utf8(env, grammar_input);
        auto grammar_sampler = llama_sampler_init_grammar(vocab, grammar.c_str(), "root");
        if (!grammar_sampler) throw std::runtime_error("Invalid extraction grammar.");
        llama_sampler_chain_add(sampler.get(), grammar_sampler); llama_sampler_chain_add(sampler.get(), llama_sampler_init_greedy());
        std::string output; bool finished = false;
        for (int i = 0; i < max_output; ++i) {
            if (cancelled) throw std::runtime_error("Inference cancelled.");
            llama_token token = llama_sampler_sample(sampler.get(), ctx.get(), -1);
            if (llama_vocab_is_eog(vocab, token)) { finished = true; break; }
            std::vector<char> piece(256); int count = llama_token_to_piece(vocab, token, piece.data(), piece.size(), 0, false);
            if (count < 0) { piece.resize(-count); count = llama_token_to_piece(vocab, token, piece.data(), piece.size(), 0, false); }
            if (count < 0) throw std::runtime_error("Output decoding failed.");
            output.append(piece.data(), count);
            auto batch = llama_batch_get_one(&token, 1);
            if (llama_decode(ctx.get(), batch) != 0) throw std::runtime_error("Generation failed or was cancelled.");
        }
        if (!finished) throw std::runtime_error("Response exceeded the output limit. Your original note is safe.");
        jbyteArray result = env->NewByteArray(output.size()); env->SetByteArrayRegion(result, 0, output.size(), reinterpret_cast<const jbyte *>(output.data())); return result;
    } catch (const std::exception & e) { env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), e.what()); return nullptr; }
}
