# Contributing

Thanks for helping improve AI Growth Agent Pro.

## Development Setup

1. Start infrastructure:

   ```bash
   docker compose up -d postgres redis
   ```

2. Start backend:

   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```

3. Start frontend:

   ```bash
   cd frontend
   npm ci
   npm run dev
   ```

## Quality Gates

Run these checks before opening a pull request:

```bash
cd backend && ./mvnw test
cd frontend && npm run test -- --run && npm run build
```

## Pull Request Guidelines

- Keep changes focused and explain the problem being solved.
- Add tests for behavior changes.
- Do not include real API keys, generated uploads, local logs, or IDE files.
- Keep Java code under `cn.example.growthagent` consistent with the existing service/controller/repository style.
