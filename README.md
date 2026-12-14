# Navega

Aplicativo desktop em **Java + libGDX (Scene2D)** para **navegar, filtrar e revisar** o banco
SQLite `triagem_hd.db` gerado pelo *Triador Local de Diretórios*.

- **100% local e offline** — nenhum dado sai da máquina.
- **Sem exclusão automática** — o app nunca apaga arquivos do disco nem linhas do banco.
- Escrita restrita aos campos de revisão humana: `review_status` e `notes`.

> Especificação completa: [`ESPECIFICACAO.md`](ESPECIFICACAO.md) ·
> Progresso por fases: [`ANDAMENTO.md`](ANDAMENTO.md)

## Interface (3 colunas)

1. **Diretórios** — árvore montada a partir de `path`/`parent_dir`.
2. **Arquivos** — tabela completa com rolagem vertical e horizontal, filtros e ordenação por coluna.
3. **Detalhes** — todos os metadados do arquivo selecionado, com quebra de linha e rolagem.

Os divisores entre as colunas são arrastáveis. A árvore é derivada do banco: diretórios sem
arquivos indexados (pastas vazias) não aparecem. Todos os diretórios indexados começam
expandidos; clicar no nome de uma pasta revela/seleciona seus subdiretórios.

## Filtros e ordenação

- A barra de filtros oferece **categoria**, **status**, **label IA**, **duplicata**,
  **score mínimo**, **tamanho mínimo (MB)** e **busca** por nome/caminho.
- **Só nesta pasta** combina os filtros com o diretório selecionado; desmarcado, a busca é
  global. Sem filtros ativos, a lista continua restrita ao diretório selecionado.
- **Aplicar** executa os filtros; **Limpar** volta à listagem normal. `Enter` nos campos de
  tamanho/busca também aplica.
- Clique em um cabeçalho para ordenar; `↑`/`↓` indica a direção. Um novo clique inverte.
- A contagem aparece no título do painel (`Arquivos (N)`) e reflete o filtro ativo.
- A roda do mouse rola o painel sob o cursor (vertical e horizontal, quando houver largura extra); não é necessário clicar primeiro.
- Nos **Detalhes**, textos longos quebram linha e o painel rola verticalmente; valores sem espaços (ex.: SHA-256) são divididos em blocos.

## Teclado

- O foco começa no painel **Diretórios** (título destacado); clicar em um painel move o foco.
- `Tab`/`Shift+Tab` alternam o foco entre Diretórios, Arquivos e Detalhes.
- `↑`/`↓` movem a seleção; `←`/`→` recolhem/expandem diretórios.
- `Home`/`End` vão ao primeiro/último item; `PageUp`/`PageDown` rolam arquivos ou detalhes.
- **`Enter`** em Diretórios passa o foco para Arquivos; em Arquivos (ou **duplo clique**)
  abre o arquivo selecionado no aplicativo padrão; em Detalhes volta para Diretórios.
- No campo do banco, **`Enter`** abre o banco informado.

## Requisitos

- Java 17+ (testado com JDK 21)
- Gradle via wrapper (incluído)
- Linux/Fedora como alvo primário (backend LWJGL3)

As dependências (libGDX 1.12.1, `sqlite-jdbc`) são baixadas pelo Gradle.

## Como executar

O app procura o banco nesta ordem:

1. `-Dnavega.db=/caminho/triagem_hd.db`
2. variável de ambiente `NAVEGA_DB`
3. `triagem_hd.db`, `../triagem_hd.db`, `../../triagem_hd.db`
4. `./triagem_hd.db`

Também é possível informar/alterar o caminho na barra superior da janela.

```bash
# executa apontando explicitamente para o banco do triador
./gradlew lwjgl3:run -Dnavega.db=/home/msilva/util/triagem/triagem_hd.db

# ou via variável de ambiente
NAVEGA_DB=/home/msilva/util/triagem/triagem_hd.db ./gradlew lwjgl3:run

# compilar e testar
./gradlew build

# gerar distribuição
./gradlew lwjgl3:installDist
```

## Estrutura do projeto

```
navega/
├── assets/fonts/            # DejaVuSans (acentuação pt-BR)
├── core/                    # lógica de UI, modelo e acesso ao SQLite
│   └── src/main/java/br/local/navega/
│       ├── NavegaApp.java
│       ├── config/          # resolução do caminho do banco
│       ├── db/              # conexão, executor, DAOs
│       ├── model/           # FileRecord, FileFilter, SortColumn, DirNode, árvore
│       ├── ui/              # skin, panes e janela principal
│       └── util/            # formatação (bytes, datas)
├── lwjgl3/                  # launcher desktop (LWJGL3)
├── ESPECIFICACAO.md
└── ANDAMENTO.md
```

## Segurança

- Somente leitura por padrão nas fases iniciais; a escrita chega na Fase 3, sempre em transação.
- `DELETE`/`DROP`/`ALTER` são bloqueados (inclusive na janela SQL da Fase 4).
- O banco é usado em modo WAL com `busy_timeout`, podendo coexistir com o triador Python.
