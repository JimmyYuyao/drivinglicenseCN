#include <napi/native_api.h>
#include "libshared_api.h"

namespace {
napi_value StartRuntime(napi_env env, napi_callback_info) {
    auto *api = libshared_symbols();
    if (!api || !api->kotlin.root.initKuikly) {
        napi_throw_error(env, nullptr, "Missing Kuikly native entry");
        return nullptr;
    }
    napi_value handle = nullptr;
    if (napi_create_int32(env, api->kotlin.root.initKuikly(), &handle) != napi_ok) {
        napi_throw_error(env, nullptr, "Cannot return Kuikly native handle");
        return nullptr;
    }
    return handle;
}

napi_value Register(napi_env env, napi_value exports) {
    napi_property_descriptor init = {
        "initKuikly", nullptr, StartRuntime, nullptr, nullptr, nullptr, napi_default, nullptr
    };
    if (napi_define_properties(env, exports, 1, &init) != napi_ok) {
        napi_throw_error(env, nullptr, "Cannot register initKuikly");
        return nullptr;
    }
    return exports;
}

napi_module module = {1, 0, nullptr, Register, "entry", nullptr, {0}};
}  // namespace

extern "C" __attribute__((constructor)) void RegisterStudyModule() {
    napi_module_register(&module);
}
