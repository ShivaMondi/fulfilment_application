# Questions

Here are 2 questions related to the codebase. There's no right or wrong answer - we want to understand your reasoning.

## Question 1: API Specification Approaches

When it comes to API spec and endpoints handlers, we have an Open API yaml file for the `Warehouse` API from which we generate code, but for the other endpoints - `Product` and `Store` - we just coded everything directly. 

What are your thoughts on the pros and cons of each approach? Which would you choose and why?

**Answer:**
Pros
Single source of truth: the API contract lives in one machine‑readable YAML/JSON file.
Code generation: reduces boilerplate; ensures handlers, models and client stubs are consistent.
Discoverability: other teams or tools (Swagger UI, testing frameworks) can consume the spec.
Validation: runtime request/response validation can be hooked in automatically.

Cons
Up‑front cost: creating and maintaining the spec takes effort; keeping it in sync with business logic can be a chore.
Less flexibility: generated code may be clunky or require manual tweaks; customizing endpoints might be harder.
Overkill for small/simple services.

## Question 2: Testing Strategy

Given the need to balance thorough testing with time and resource constraints, how would you prioritize tests for this project? 

Which types of tests (unit, integration, parameterized, etc.) would you focus on, and how would you ensure test coverage remains effective over time?

**Answer:**


Keep Coverage upto date

1. Add tests when fixing bugs or adding features rather than chasing a percentage number. 
2. Run coverage tools in CI and review trends; focus on untested code paths that are exercised by real‑world use cases. 
3. Refactor tests to remove duplication and keep them maintainable


```
