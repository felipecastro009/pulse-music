# V9 · cache, preferências e sessão

| Classe | Estado atual | Evolução proposta |
|---|---|---|
| Catálogo, resultados e recomendações | Catálogo determinístico em memória | Cache por provedor, região, conta e consulta. TTL, limite de tamanho e invalidação em logout ou mudança de contexto |
| Capas e paletas | Recursos locais e cache de processo | Cache de capas licenciadas, limitado e descartável. Paletas são derivadas da identidade da arte |
| Favoritos, buscas recentes e downloads simulados | SharedPreferences | Manter enquanto simples. Avaliar Room se houver volume, relacionamentos ou transações; DataStore para preferências somente com benefício comprovado |
| Idioma | LocaleManager no Android 13+; preferência no Android anterior | Integração por app e restauração pela plataforma |
| Navegação, fila e posição | Estado salvo quando aplicável; motor retido pelo ViewModel | Depois de encerrar o processo, snapshot versionado por ID de ocorrência e posição, sem autoplay implícito. Pendente |

A sessão sobrevive à recriação normal da Activity. Encerrar o processo reinicia a sessão simulada, preservando as preferências. Limpar cache é distinto de limpar dados. O catálogo empacotado não depende de cache de rede. Credenciais ficam fora de qualquer cache.
