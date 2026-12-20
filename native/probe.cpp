// Standalone API 29+ diagnostic. The production keyboard never calls this.
#include <android/NeuralNetworks.h>
#include <jni.h>
#include <cmath>
#include <chrono>
#include <string>

namespace {
struct Resources {
    ANeuralNetworksModel *model=nullptr;
    ANeuralNetworksCompilation *compiled=nullptr;
    ~Resources() {
        ANeuralNetworksCompilation_free(compiled);
        ANeuralNetworksModel_free(model);
    }
};
struct Run {
    ANeuralNetworksExecution *exec=nullptr;
    ~Run() { ANeuralNetworksExecution_free(exec); }
};
#define TRY(call) if((call)!=ANEURALNETWORKS_NO_ERROR) return "unavailable"
std::string bench(ANeuralNetworksDevice *device,const float *weights,float reference) {
    Resources state;
    TRY(ANeuralNetworksModel_create(&state.model));
    auto model=state.model;
    uint32_t inputShape[]={1,14};
    ANeuralNetworksOperandType initial{ANEURALNETWORKS_TENSOR_FLOAT32,2,inputShape,0.f,0};
    TRY(ANeuralNetworksModel_addOperand(model,&initial));
    uint32_t previous=0;
    const uint32_t widths[]={14,24,8,1};
    for(uint32_t layer=0;layer<3;layer++) {
        uint32_t m=widths[layer], n=widths[layer+1], shape[]={n,m}, out[]={1,n};
        ANeuralNetworksOperandType matrix{ANEURALNETWORKS_TENSOR_FLOAT32,2,shape,0.f,0};
        ANeuralNetworksOperandType bias{ANEURALNETWORKS_TENSOR_FLOAT32,1,&n,0.f,0};
        ANeuralNetworksOperandType activation{ANEURALNETWORKS_INT32,0,nullptr,0.f,0};
        ANeuralNetworksOperandType output{ANEURALNETWORKS_TENSOR_FLOAT32,2,out,0.f,0};
        TRY(ANeuralNetworksModel_addOperand(model,&matrix));
        TRY(ANeuralNetworksModel_addOperand(model,&bias));
        TRY(ANeuralNetworksModel_addOperand(model,&activation));
        TRY(ANeuralNetworksModel_addOperand(model,&output));
        int32_t op=layer<2?ANEURALNETWORKS_FUSED_RELU:ANEURALNETWORKS_FUSED_NONE;
        TRY(ANeuralNetworksModel_setOperandValue(model,previous+1,weights,m*n*sizeof(float)));
        weights+=m*n;
        TRY(ANeuralNetworksModel_setOperandValue(model,previous+2,weights,n*sizeof(float)));
        weights+=n;
        TRY(ANeuralNetworksModel_setOperandValue(model,previous+3,&op,sizeof(op)));
        uint32_t inputs[]={previous,previous+1,previous+2,previous+3};
        previous+=4;
        TRY(ANeuralNetworksModel_addOperation(model,ANEURALNETWORKS_FULLY_CONNECTED,4,inputs,1,&previous));
    }
    uint32_t begin=0;
    TRY(ANeuralNetworksModel_identifyInputsAndOutputs(model,1,&begin,1,&previous));
    TRY(ANeuralNetworksModel_finish(model));
    const ANeuralNetworksDevice *devices[]={device};
    bool supported[3]={};
    TRY(ANeuralNetworksModel_getSupportedOperationsForDevices(model,devices,1,supported));
    if(!supported[0] || !supported[1] || !supported[2]) return "unsupported";
    TRY(ANeuralNetworksCompilation_createForDevices(model,devices,1,&state.compiled));
    TRY(ANeuralNetworksCompilation_finish(state.compiled));
    float input[14]={}, result=0;
    for(int j=0;j<14;j++) input[j]=j/14.f;
    using clock=std::chrono::steady_clock;
    clock::time_point start;
    for(int i=0;i<=12;i++) {
        if(i==1) start=clock::now();
        Run run;
        TRY(ANeuralNetworksExecution_create(state.compiled,&run.exec));
        TRY(ANeuralNetworksExecution_setInput(run.exec,0,nullptr,input,sizeof(input)));
        TRY(ANeuralNetworksExecution_setOutput(run.exec,0,nullptr,&result,sizeof(result)));
        TRY(ANeuralNetworksExecution_compute(run.exec));
        if(!std::isfinite(result) || std::abs(1.f/(1.f+std::exp(-result))-reference)>.001f)
            return "score mismatch";
    }
    auto us=std::chrono::duration_cast<std::chrono::microseconds>(clock::now()-start).count()/12;
    return std::to_string(us)+" us";
}
}
extern "C" JNIEXPORT jstring JNICALL Java_dev_steadytouch_Acceleration_run(
    JNIEnv *env,jobject,jfloatArray packed,jfloat reference) {
    if(env->GetArrayLength(packed)!=569) return nullptr;
    float values[569];
    env->GetFloatArrayRegion(packed,0,569,values);
    uint32_t count=0;
    ANeuralNetworks_getDeviceCount(&count);
    std::string report;
    for(uint32_t i=0;i<count;i++) {
        ANeuralNetworksDevice *device=nullptr;
        int32_t type=0;
        if(ANeuralNetworks_getDevice(i,&device) || ANeuralNetworksDevice_getType(device,&type)) continue;
        if(type!=ANEURALNETWORKS_DEVICE_GPU && type!=ANEURALNETWORKS_DEVICE_ACCELERATOR) continue;
        report+=type==ANEURALNETWORKS_DEVICE_GPU?"GPU  ":"Accelerator  ";
        report+=bench(device,values,reference)+"\n";
    }
    return env->NewStringUTF(report.empty()?"No compatible GPU or accelerator exposed by NNAPI":report.c_str());
}
