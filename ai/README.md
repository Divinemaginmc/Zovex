# Environment setup

## Prerequisites

- Install CMake
- Install the NDK and set the `ANDROID_NDK` environment variable

## git submodule

Run the following command from the repository root to initialize the submodule:

```bash
git submodule update --init --recursive
```

Note: run this command from the git repository root (`zovex/`), not from `src/main/cpp/mnn`.

## Build libMNN.so

Enter the `src/main/cpp/mnn` directory and run the following:

```bash
./build.sh
```
