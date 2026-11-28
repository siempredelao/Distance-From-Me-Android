#
# Copyright (c) 2021 David Aguiar Gonzalez
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
# http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#

# Firebase Crashlytics (https://firebase.google.com/docs/crashlytics/android/get-deobfuscated-reports)
-keepattributes SourceFile,LineNumberTable        # Keep file names and line numbers.
# Keep the exception names too. Without this R8 merges exception classes into unrelated ones, which the mapping can't
# undo: in a 2026-11-28 build HttpException became Play Review's zzu, and InsertDistanceException left no class behind
-keep public class * extends java.lang.Exception
