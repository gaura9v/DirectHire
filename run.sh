#!/bin/sh
cd "$(dirname "$0")" || exit 1
mkdir -p out && javac -d out src/Job.java src/JobPortal.java && exec java -cp out JobPortal
