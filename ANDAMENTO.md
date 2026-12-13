# Navega — Andamento do Projeto

Acompanhamento da evolução por **fases testáveis**. Cada fase tem um entregável que você pode
rodar e validar antes de seguir para a próxima.

Legenda: **✅ concluído** · **🧪 aguardando seu teste** · **🚧 em andamento** · **⏳ pendente**

> Especificação: [`ESPECIFICACAO.md`](ESPECIFICACAO.md) · Visão geral: [`README.md`](README.md)

---

## Resumo das fases

| Fase | Tema | Status | Entregável testável |
| :---: | :--- | :---: | :--- |
| **1** | Fundação e leitura | ✅ / 🧪 | Janela com 3 colunas; árvore por `path`; lista paginada; detalhes somente leitura |
| **2** | Filtros e ordenação | ⏳ | Painel de filtros, ordenação por coluna e contagens |
| **3** | Edição | ⏳ | Editar arquivo; lote por diretório/filtro/seleção; transações |
| **4** | Janela SQL | ⏳ | Referência de schema, pré-visualização, transação, whitelist |
| **5** | Segurança e polimento | ⏳ | Modo somente leitura, backup, exportar CSV, atalhos, distribuição |

---

## Fase 1 — Fundação e leitura ✅ (aguardando seu teste 🧪)

### Entregue

- [x] Projeto Gradle multimódulo (`core` + `lwjgl3`) com wrapper (`./gradlew`).
- [x] Janela libGDX/LWJGL3 (1360×800, redimensionável) e skin programática.
- [x] Fontes DejaVu + FreeType com acentuação pt-BR.
- [x] Resolução do caminho do banco (`-Dnavega.db`, `NAVEGA_DB`, busca relativa) + campo **Abrir/Recarregar**.
- [x] Camada de banco assíncrona (`DbExecutor`, thread única) e DAOs (`FileDao`, `DirectoryDao`).
- [x] **Coluna 1 — Diretórios:** árvore derivada de `parent_dir`/`path`, com contagem agregada.
- [x] **Coluna 2 — Arquivos:** tabela com nome, categoria, tamanho, status, label IA, score, duplicata; paginação de 200.
- [x] **Coluna 3 — Detalhes:** todos os campos formatados (bytes, datas, hash, IA, revisão).
- [x] Barra de resumo global no topo e rodapé com status/erros.
- [x] Testes unitários: árvore de diretórios, DAO (stats/página/nulos), banco inexistente.
- [x] Build e distribuição (`installDist`) OK.

### Como testar

```bash
cd /home/msilva/util/triagem/navega

# 1) testes automatizados (devem passar)
./gradlew :core:test

# 2) abrir a aplicação (usa o triagem_hd.db encontrado automaticamente)
./gradlew lwjgl3:run

# ou aponte explicitamente o banco:
NAVEGA_DB=/home/msilva/util/triagem/triagem_hd.db ./gradlew lwjgl3:run
```

### Roteiro de aceite

1. A janela **“Navega — Triagem HD”** abre sem erros.
2. O caminho do banco aparece na barra superior; o rodapé mostra **“Banco aberto: …”**.
3. A coluna **Diretórios** exibe a árvore; uma pasta com arquivos já vem selecionada.
4. A coluna **Arquivos** lista os arquivos da pasta (ordenados por tamanho desc).
5. Clicar num arquivo preenche a coluna **Detalhes** (path, tamanho, datas, sha256, IA, status…).
6. Os botões **< Anterior / Próxima >** paginam quando há mais de 200 arquivos.
7. Expandir/recolher nós da árvore troca a listagem do diretório.
8. Alterar o caminho e clicar **Abrir** carrega outro banco; caminho inválido mostra erro no rodapé.
9. **Recarregar** reflete alterações feitas no banco por outro programa (ex.: o triador Python).

### Limitações conhecidas desta fase

- Somente **leitura** (edição chega na Fase 3).
- Árvore montada em memória (ok para dezenas de milhares de diretórios; lazy loading na Fase 2+).
- Sem filtros, ordenação por coluna ou multi-seleção ainda.
- Coluna 2 lista os arquivos **diretos** da pasta selecionada (subárvore entra na Fase 2/3).

---

## Fase 2 — Filtros e ordenação ⏳

Objetivo: refinar a lista sem navegar pasta a pasta.

- [ ] Painel de filtros: categoria, status, label IA, duplicata, score mínimo, tamanho mínimo, busca.
- [ ] Combinar filtro com o diretório selecionado.
- [ ] Ordenação por coluna (clique no cabeçalho).
- [ ] Contagem total do filtro e indicador de filtro ativo.
- [ ] Árvore com carga *lazy* por nível (escala para bases grandes).

**Aceite:** aplicar filtros altera a lista e o total; ordenar por qualquer coluna funciona; nada é gravado.

---

## Fase 3 — Edição ⏳

- [ ] Editar `review_status` e `notes` de um arquivo na coluna 3.
- [ ] Edição em lote por **diretório (subárvore)**, por **filtro** e por **seleção** (Shift/Ctrl).
- [ ] Diálogo com contagem de afetados, pré-visualização e transação (`commit`/`rollback`).
- [ ] Atualização da lista após salvar.

**Aceite:** alterações persistem no banco; contagem de afetados confere; erro faz rollback; nada além de `review_status`/`notes` é alterado.

---

## Fase 4 — Janela SQL ⏳

- [ ] Janela com editor multilinha e histórico.
- [ ] Painel de referência via `PRAGMA table_info(files)` (tabela + colunas + editável/somente leitura).
- [ ] Pré-visualizar afetados (executa e faz rollback).
- [ ] Executar em transação com **Commit/Rollback** explícitos.
- [ ] Whitelist de `UPDATE` (`review_status`, `notes`), `WHERE` obrigatório, bloqueio de `DELETE/DROP/ALTER/...`.

**Aceite:** SELECT/UPDATE permitidos funcionam; instruções proibidas são rejeitadas; fechar sem decidir faz rollback.

---

## Fase 5 — Segurança e polimento ⏳

- [ ] Modo somente leitura (toggle) e backup automático antes da 1ª escrita.
- [ ] Exportar CSV do filtro atual.
- [ ] Atalhos de teclado (`F5`, `Ctrl+F`, `Ctrl+Enter`, `Esc`).
- [ ] Ajustes de UX (padding, larguras, mensagens) e empacotamento final.

**Aceite:** backup gerado antes de escrever; CSV exportado; atalhos funcionam; distribuição executa fora do Gradle.

---

## Registro de progresso

### 2026-12-13 — Fase 1 implementada

- Estrutura Gradle criada; wrapper gerado (Gradle 8.6).
- libGDX 1.12.1 + `sqlite-jdbc` 3.55.0.0 integrados.
- UI de 3 colunas, camada de banco assíncrona e testes unitários.
- `./gradlew build` e `./gradlew :core:test` passam.
- Teste de fumaça: aplicação permaneceu aberta por 12s sem exceções (execução via `installDist`).

## Próximo passo

Validar a Fase 1 pelo roteiro acima e então iniciar a **Fase 2 (filtros e ordenação)**.
