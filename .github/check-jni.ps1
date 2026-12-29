# Verify the short JNI names used by the three non-overloaded Kotlin bridges.
$ErrorActionPreference = 'Stop'
$types = @{
    Any='jobject'; Unit='void'; Boolean='jboolean'; Int='jint'; Float='jfloat'; String='jstring'
    ByteArray='jbyteArray'; BooleanArray='jbooleanArray'; IntArray='jintArray'
    'Array<String>'='jobjectArray'; ByteBuffer='jobject'; 'android.content.res.AssetManager'='jobject'
}
$errorsFound = 0
foreach ($core in 'gambatte','mgba','melonds') {
    $root = Join-Path $PSScriptRoot "../emulation/$core/src/main"
    $file = Get-ChildItem "$root/java" -Recurse -Filter '*Core.kt'
    $kt = Get-Content $file.FullName -Raw
    $cpp = Get-Content "$root/cpp/jni/$($core)_jni.cpp" -Raw
    $package = [regex]::Match($kt,'(?m)^package ([\w.]+)').Groups[1].Value.Replace('.','_')
    $prefix = "Java_$($package)_$($file.BaseName)_"
    $methods = [regex]::Matches($kt,'external\s+fun\s+(\w+)\(([^)]*)\):\s*([\w.]+)')
    if (!$methods.Count -or $methods.Count -ne [regex]::Matches($kt,'external\s+fun').Count) {
        throw "Unparsed declarations in $core"
    }
    foreach ($method in $methods) {
        $name = $method.Groups[1].Value
        $expected = @('JNIEnv*','jobject')
        foreach ($arg in $method.Groups[2].Value.Split(',', [StringSplitOptions]::RemoveEmptyEntries)) {
            $type = $arg.Split(':')[-1].Trim().TrimEnd('?')
            if (!$types.ContainsKey($type)) { throw "Unknown type $type" }
            $expected += $types[$type]
        }
        $export = [regex]::Match($cpp,"JNIEXPORT\s+(\w+)\s+JNICALL\s+Java_\w+_$name\(([^)]*)\)")
        $actual = $export.Groups[2].Value.Split(',') | ForEach-Object { ($_.Trim() -split '\s+')[0] }
        if (!$export.Value.Contains("$prefix$name(") -or
            $export.Groups[1].Value -cne $types[$method.Groups[3].Value] -or
            ($expected -join ',') -cne ($actual -join ',')) {
            Write-Output "$core $name signature mismatch"
            $errorsFound++
        }
    }
    Write-Output "$core checked $($methods.Count) methods"
}
if ($errorsFound) { throw "$errorsFound incompatible JNI bindings" }
