package com.divinemaginmc.highlight.languages

import com.divinemaginmc.highlight.core.Language
import com.divinemaginmc.highlight.languages.bash.bash
import com.divinemaginmc.highlight.languages.c.c
import com.divinemaginmc.highlight.languages.cmake.cmake
import com.divinemaginmc.highlight.languages.cpp.cpp
import com.divinemaginmc.highlight.languages.csharp.csharp
import com.divinemaginmc.highlight.languages.css.css
import com.divinemaginmc.highlight.languages.dart.dart
import com.divinemaginmc.highlight.languages.diff.diff
import com.divinemaginmc.highlight.languages.dockerfile.dockerfile
import com.divinemaginmc.highlight.languages.go.go
import com.divinemaginmc.highlight.languages.glsl.glsl
import com.divinemaginmc.highlight.languages.ini.ini
import com.divinemaginmc.highlight.languages.java.java
import com.divinemaginmc.highlight.languages.javascript.javascript
import com.divinemaginmc.highlight.languages.json.json
import com.divinemaginmc.highlight.languages.kotlin.kotlin
import com.divinemaginmc.highlight.languages.latex.latex
import com.divinemaginmc.highlight.languages.lua.lua
import com.divinemaginmc.highlight.languages.markdown.markdown
import com.divinemaginmc.highlight.languages.php.php
import com.divinemaginmc.highlight.languages.powershell.powershell
import com.divinemaginmc.highlight.languages.properties.properties
import com.divinemaginmc.highlight.languages.python.python
import com.divinemaginmc.highlight.languages.rust.rust
import com.divinemaginmc.highlight.languages.ruby.ruby
import com.divinemaginmc.highlight.languages.sql.sql
import com.divinemaginmc.highlight.languages.swift.swift
import com.divinemaginmc.highlight.languages.typescript.typescript
import com.divinemaginmc.highlight.languages.xml.xml
import com.divinemaginmc.highlight.languages.yaml.yaml

/**
 * Every grammar bundled with the highlighter.
 *
 * Each entry builds a fresh mode tree: compilation mutates modes in place, mirroring `highlight.js`.
 */
internal fun builtinLanguages(): List<Language> = listOf(
    json(),
    ini(),
    cmake(),
    go(),
    glsl(),
    yaml(),
    bash(),
    dockerfile(),
    javascript(),
    typescript(),
    xml(),
    css(),
    dart(),
    java(),
    kotlin(),
    latex(),
    lua(),
    powershell(),
    properties(),
    python(),
    c(),
    cpp(),
    csharp(),
    sql(),
    diff(),
    markdown(),
    rust(),
    ruby(),
    php(),
    swift(),
)
