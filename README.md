# Monitor de Produção

Aplicação de monitoramento industrial composta por uma API REST Spring Boot e um cliente desktop Swing. O painel consulta a API, acompanha indicadores de produção, permite selecionar períodos móveis de um minuto a um ano, exibe o histórico das leituras e trata alertas. As senhas são armazenadas com hash e a API exige autenticação; use HTTPS ao conectar a um servidor remoto.

## Executar localmente

Use Java 17 ou superior. Configure o primeiro administrador por variáveis de ambiente e, em um terminal, inicie a API:

```powershell
$env:MONITOR_ADMIN_CODE = "ADMIN-TESTE"
$env:MONITOR_ADMIN_NAME = "Administrador"
$env:MONITOR_ADMIN_PASSWORD = "substitua-por-uma-senha-forte"
.\mvnw.cmd spring-boot:run
```

As senhas devem ter pelo menos 12 caracteres. O bootstrap cria ou promove esse código somente quando não existe administrador ativo; depois disso, as contas são gerenciadas pela interface. Se o banco já contém trabalhadores, o código configurado pode ser o de um deles. No perfil `dev`, `ADMIN-TESTE` é o código padrão quando `MONITOR_ADMIN_CODE` não é definido; basta configurar `MONITOR_ADMIN_PASSWORD` para habilitar o login. Em outros perfis, defina também `MONITOR_ADMIN_CODE`. Fechar a janela de login pelo **X** cancela a entrada e encerra o cliente. Sem um administrador inicial ou outro administrador ativo, o login não será possível.

Em outro terminal, inicie o cliente Swing:

```powershell
.\mvnw.cmd exec:java
```

O cliente usa `http://localhost:8080/` por padrão. Para apontar para outra instância da API, configure `MONITOR_API_URL` antes de iniciar o cliente:

```powershell
$env:MONITOR_API_URL = "http://localhost:8080/"
.\mvnw.cmd exec:java
```

O painel atualiza os dados periodicamente e também oferece o botão **Atualizar agora**. As requisições HTTP são executadas em segundo plano para manter a interface responsiva.

## Executar os testes

No PowerShell, abra a pasta raiz do projeto e execute todos os testes com o Maven Wrapper:

```powershell
.\mvnw.cmd test
```

Para limpar os resultados anteriores antes de testar:

```powershell
.\mvnw.cmd clean test
```

É possível executar uma classe específica pelo nome, por exemplo:

```powershell
.\mvnw.cmd -Dtest=MonitorProducaoRegrasTests test
.\mvnw.cmd -Dtest=ExportadorCsvTests test
```

Os resultados detalhados ficam em `target/surefire-reports`. Use Java 17 ou superior e configure `JAVA_HOME` para o JDK instalado.

## Simulador de máquinas

Na seção **Simulação** do cliente, **Iniciar simulação** cadastra (se necessário) quatro máquinas e envia leituras a cada 60 segundos para os cenários de produção normal, baixa e superprodução. A máquina do cenário de superprodução tem limite máximo configurado e envia acima dele; a máquina do cenário de ausência fica cadastrada sem receber leituras. **Gerar CSV com 100 leituras** cria `dados/leituras_sinteticas.csv`, distribuídas pelos quatro cenários.

Para instalações existentes usando o perfil `prod`, aplique os scripts de banco pendentes antes de iniciar a nova versão: `src/main/resources/db/migration/V2__chave_evento_leitura.sql`, `V3__maintenance_workers_and_alerts.sql`, `V4__system_versions.sql` e `V5__worker_accounts_and_roles.sql`, conforme os scripts ainda não aplicados. O perfil `dev` atualiza a estrutura automaticamente.

## Exportar dados

Na visão geral, use **Exportar indicadores CSV** para salvar os indicadores exibidos. No histórico, selecione uma máquina, consulte suas leituras e use **Exportar leituras CSV**. Os arquivos são gravados em UTF-8; campos com vírgulas, aspas ou quebras de linha são escapados no formato CSV.

## Importar leituras e configurar o monitoramento

Na barra lateral, use **Importação CSV** para selecionar um arquivo de leituras. O cabeçalho deve conter `maquina_id`, `inicio_intervalo`, `fim_intervalo`, `quantidade` e `unidade`; `chave_evento` é opcional. Linhas válidas são enviadas à API e linhas rejeitadas aparecem na tabela do painel com o número da linha e o motivo.

Use **Configurações** para salvar ou restaurar o arquivo binário `monitor-config.dat`. O arquivo contém assinatura, versão, janela de indicadores, limite de ausência e os limites e intervalos das máquinas monitoradas. Se o cliente Swing já estiver aberto, feche-o e execute novamente `.\mvnw.cmd exec:java` para carregar a interface atualizada.

Os painéis de indicadores, máquinas, alertas e histórico têm seletores de período independentes: último minuto, hora, dia, semana, mês (30 dias) ou ano (365 dias). Máquinas e alertas ainda ativos continuam visíveis como estado operacional atual; alertas resolvidos e leituras seguem o período selecionado no respectivo painel. A exportação de indicadores e de leituras respeita o período de seu painel. Essas seleções não alteram a janela operacional configurada em **Configurações**.

## Edição, manutenção e alertas

Os cabeçalhos das tabelas podem ser clicados para ordenar os registros. Em **Máquinas** e **Histórico**, selecione um registro e use **Editar** para alterar seus dados e, se necessário, seu ID na mesma operação. Exclusões e edições exigem um código de trabalhador cadastrado; a troca de ID da máquina preserva os vínculos com leituras e alertas.

Cada painel tem seu próprio botão **Limpar painel**. Ele limpa a visualização atual sem apagar registros; os dados voltam a aparecer na próxima atualização automática, limitados ao período selecionado.

Em **Configurações**, a lista de versões é atualizada automaticamente junto com o painel e contém snapshots criados antes de alterações importantes (edições, exclusões, ações manuais em alertas e mudanças na janela). Leituras novas não criam uma versão. Selecione uma versão e informe o código de um trabalhador cadastrado para restaurar máquinas, leituras, alertas e a janela de indicadores. O estado atual também é salvo como versão antes da restauração.

Após entrar com uma conta admin, use **Trabalhadores** para cadastrar contas de trabalhador ou admin, editar código/nome/perfil/senha e desativar ou reativar contas. A desativação preserva os registros históricos associados. Contas existentes sem senha precisam receber uma senha pelo admin antes de poderem entrar. Use **Sair** no cabeçalho para voltar à tela de login sem fechar a aplicação. Reconhecer, resolver ou colocar um alerta em manutenção usa a identidade autenticada; resolver e colocar em manutenção também exige observações.
