# Teste instável e poluição de estado

Quando a suíte falha, não repita até passar. Primeiro verifique se a mudança causou a falha. Execute o teste focado em ambiente descartável e compare com a base limpa quando necessário. Se passa isolado e falha na suíte, procure estado que vaza: arquivo, banco, mock global, variável ou ordem. Identifique o teste poluidor por bissecção ou execute `scripts/find-polluter.py` com alvo e comando focados. Corrija a limpeza no teste que polui.

Se falha de modo intermitente sozinho, substitua espera fixa por espera da condição observável, exceto quando o tempo é o comportamento testado. Registre a hipótese, reprodução, causa e resultado no lote. Se não conseguir provar a causa, reporte o gate como inconclusivo; uma repetição verde não apaga a falha anterior.
