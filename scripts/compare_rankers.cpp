// Desktop CPU feasibility probe. Fictional text only. Same total margin as native/rank.cpp.
#include <llama.h>
#include <algorithm>
#include <vector>
#include <string>
#include <cmath>
#include <iostream>
#include <chrono>
int main(int argc,char**argv){
 if(argc!=2)return 2;
 llama_backend_init();
 auto cfg=llama_model_default_params();cfg.n_gpu_layers=0;
 auto model=llama_model_load_from_file(argv[1],cfg);if(!model)return 3;
 auto vocab=llama_model_get_vocab(model);
 auto score=[&](std::string s){
    s="Message: "+s+"\n";
    std::vector<llama_token> ids(128);
    int n=llama_tokenize(vocab,s.data(),s.size(),ids.data(),128,false,false);
    if(n<3)std::exit(4);
    auto opt=llama_context_default_params();opt.n_ctx=256;opt.n_threads=3;opt.n_threads_batch=3;
    auto ctx=llama_init_from_model(model,opt);
    auto batch=llama_batch_get_one(ids.data(),n-1);
    std::vector<int8_t> mask(n-1,1);batch.logits=mask.data();
    if(!ctx||llama_decode(ctx,batch))std::exit(5);
    double total=0;
    for(int j=0;j<n-1;j++){
        auto x=llama_get_logits_ith(ctx,j);
        int size=llama_vocab_n_tokens(vocab);
        double m=*std::max_element(x,x+size),sum=0;
        for(int k=0;k<size;k++)sum+=std::exp(x[k]-m);
        total+=x[ids[j+1]]-m-std::log(sum);
    }
    llama_free(ctx);return total;
 };
 std::vector<std::pair<std::string,std::string>> cases={
 {"they is going home","they are going home"},{"she have a new book","she has a new book"},
 {"we was late today","we were late today"},{"he are here","he is here"},
 {"i am eating a apple","i am eating an apple"},{"i has time today","i have time today"},
 {"we need a umbrella","we need an umbrella"},{"she are in the room","she is in the room"},
 {"they has the tickets","they have the tickets"},{"he have a dog","he has a dog"},
 {"we is at home","we are at home"},{"i is on the train","i am on the train"}};
 auto start=std::chrono::steady_clock::now();int wins=0,bad=0;
 for(auto &p:cases){double d=score(p.second)-score(p.first);wins+=d>3.5;bad+=d< -3.5;}
 std::cout<<"corrected="<<wins<<" reverseErrors="<<bad<<" pairs="<<cases.size()<<" ms="<<std::chrono::duration_cast<std::chrono::milliseconds>(std::chrono::steady_clock::now()-start).count()<<"\n";
 llama_model_free(model);
}
