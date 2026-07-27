# Diagrams

The primary diagrams are embedded (as Mermaid) directly in [`../ARCHITECTURE.md`](../ARCHITECTURE.md).
The `.mmd` files here are standalone sources you can render with the Mermaid CLI or
[mermaid.live](https://mermaid.live):

```bash
npx @mermaid-js/mermaid-cli -i order-saga-sequence.mmd -o order-saga-sequence.svg
```

- `container.mmd` — C4 container view of the platform.
- `order-saga-sequence.mmd` — the order-placement Saga (happy path + compensation).
