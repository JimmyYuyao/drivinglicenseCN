cmake_minimum_required(VERSION 3.16)
project(DrivingLicenseCN LANGUAGES CXX)

if(DEFINED PACKAGE_FIND_FILE)
    include("${PACKAGE_FIND_FILE}")
endif()

set(ENTRY_DIR "${CMAKE_CURRENT_SOURCE_DIR}/../../..")
set(SHARED_PATH "${ENTRY_DIR}/libs/${OHOS_ARCH}/libshared.so")
set(HEADER_DIR "${ENTRY_DIR}/generated/kuikly")
set(RENDER_PATH "${ENTRY_DIR}/oh_modules/@kuikly-open/render/libs/${OHOS_ARCH}/libkuikly.so")

if(NOT EXISTS "${SHARED_PATH}" OR NOT EXISTS "${HEADER_DIR}/libshared_api.h")
    message(FATAL_ERROR "Run Gradle -c settings.ohos.gradle.kts :shared:stageOhosDebug for arm64-v8a before building entry.")
endif()
if(NOT EXISTS "${RENDER_PATH}")
    message(FATAL_ERROR "Missing Kuikly renderer. Run ohpm install --all in ohosApp.")
endif()

add_library(study SHARED IMPORTED)
set_target_properties(study PROPERTIES IMPORTED_LOCATION "${SHARED_PATH}")
add_library(renderer SHARED IMPORTED)
set_target_properties(renderer PROPERTIES IMPORTED_LOCATION "${RENDER_PATH}")

add_library(entry SHARED napi_init.cpp)
target_include_directories(entry PRIVATE "${HEADER_DIR}")
target_link_libraries(entry PRIVATE libace_napi.z.so study renderer)
