#include <jni.h>
#include "llama.h"
#include <vector>
#include <cmath>
#include <string>
#include <algorithm>
#include <memory>

// Serial worker owns the weights. KV state never survives a request.
static std::unique_ptr<llama_model,decltype(&llama_model_free)> model(nullptr,llama_model_free);
extern "C" JNIEXPORT void JNICALL Java_dev_steadytouch_LocalRanker_release(JNIEnv*,jobject) {
    model.reset();
}
static std::string readString(JNIEnv *env,jstring src) {
    auto p=env->GetStringUTFChars(src,nullptr);
    if(!p) return "";
    std::string out(p);
    env->ReleaseStringUTFChars(src,p);
    return out;
}
extern "C" JNIEXPORT jint JNICALL Java_dev_steadytouch_LocalRanker_choose(
    JNIEnv* env,jobject,jstring file,jobjectArray choices,jdoubleArray penalties) {
    static const bool initialized=[] {
        llama_log_set([](enum ggml_log_level,const char*,void*){},nullptr);
        llama_backend_init();
        return true;
    }();
    auto cfg=llama_model_default_params();
    cfg.n_gpu_layers=0;
    if(!model) model.reset(llama_model_load_from_file(readString(env,file).c_str(),cfg));
    if(!model) return -1;
    auto opt=llama_context_default_params();
    opt.n_ctx=256; opt.n_batch=128; opt.n_ubatch=128;
    opt.n_threads=3; opt.n_threads_batch=3;
    std::unique_ptr<llama_context,decltype(&llama_free)> ctx(llama_init_from_model(model.get(),opt),llama_free);
    if(!ctx) return -1;
    auto vocab=llama_model_get_vocab(model.get());
    const int n=llama_vocab_n_tokens(vocab);
    double best=-1e20;
    int selected=-1;
    const int size=env->GetArrayLength(choices);
    if(size<2 || size>5 || env->GetArrayLength(penalties)!=size) return -1;
    std::vector<std::vector<llama_token>> tokens(size);
    int common=128;
    for(int i=0;i<size;i++) {
        std::string text="Message: "+readString(env,(jstring)env->GetObjectArrayElement(choices,i))+"\n";
        auto &ids=tokens[i];
        ids.resize(128);
        int count=llama_tokenize(vocab,text.data(),text.size(),ids.data(),128,false,false);
        if(count<3) return -1;
        ids.resize(count);
        common=std::min(common,count-1);
        for(int k=0;k<common;k++) if(ids[k]!=tokens[0][k]) { common=k; break; }
    }
    // Shared next-token losses cancel. Recompute the final common token to
    // obtain logits for the first differing token on every path.
    int prefix=std::max(0,common-1);
    if(prefix && llama_decode(ctx.get(),llama_batch_get_one(tokens[0].data(),prefix))) return -1;
    for(int i=0;i<size;i++) {
        auto &ids=tokens[i];
        int count=ids.size();
        if(i && !llama_kv_self_seq_rm(ctx.get(),-1,prefix,-1)) return -1;
        std::vector<int8_t> logits(count-1-prefix,1);
        auto batch=llama_batch_get_one(ids.data()+prefix,count-1-prefix);
        batch.logits=logits.data();
        if(llama_decode(ctx.get(),batch)) return -1;
        double score=0;
        for(int j=prefix;j<count-1;j++) {
            const float* x=llama_get_logits_ith(ctx.get(),j-prefix);
            if(!x) return -1;
            double m=*std::max_element(x,x+n), z=0;
            for(int k=0;k<n;k++) z+=std::exp(x[k]-m);
            score+=x[ids[j+1]]-m-std::log(z);
        }
        jdouble cost=0;
        env->GetDoubleArrayRegion(penalties,i,1,&cost);
        score-=cost;
        if(score>best+(selected==0?1.25:0)) {best=score; selected=i;}
    }
    return selected;
}
