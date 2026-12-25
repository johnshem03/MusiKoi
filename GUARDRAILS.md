# MusiKoi Workspace & System Safety Guardrails

These rules are non-negotiable and apply to every command and file operation:

1. **Strict Directory Sandbox:** Operations are strictly confined to `C:\uKoi Projects\MusiKoi` and its subdirectories ONLY.
2. **Zero External File Operations:** NEVER create, read, modify, move, or delete any file or folder outside `C:\uKoi Projects\MusiKoi`.
3. **No Destructive System Commands:** NEVER execute destructive shell commands (`rm -rf`, `del /s`, `rmdir /s`, `Remove-Item -Recurse -Force`, registry edits, environment variable wipes, or wildcards) targeting parent directories, `C:\`, `C:\Users\`, or OS/system paths.
4. **Safe Batch Operations:** Never delete or overwrite more than 3 existing files at once without pausing to list the exact paths and asking for explicit user confirmation.
5. **Persist Guardrails:** This file (`C:\uKoi Projects\MusiKoi\GUARDRAILS.md`) serves as the persistent guardrail record for the workspace.
