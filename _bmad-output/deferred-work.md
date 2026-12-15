- source_plan: `_bmad-output/plan-black-todo-android-apk.md`
  summary: Add a unit/integration test harness covering the I/O & Edge-Case Matrix (add/toggle/delete, restart persistence, corrupt JSON, long-list recycling).
  evidence: The shipped build has no test framework (direct kotlinc/d8 pipeline, no Gradle, framework-only boundary), so the matrix rows were verified by build + reasoning, not by executed tests.
