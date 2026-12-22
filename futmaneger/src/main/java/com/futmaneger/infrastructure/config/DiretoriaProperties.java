package com.futmaneger.infrastructure.config;

import com.futmaneger.infrastructure.persistence.entity.AlvoMeta;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "futmaneger.diretoria")
public class DiretoriaProperties {
    private int confiancaInicial = 60;
    private int limiteAviso = 40;
    private int limiteUltimato = 20;
    private int pisoCarencia = 15;
    private int carenciaJogos = 5;
    private int impactoDividaAlto = -2;
    private int impactoDividaCritico = -10;
    private int derrotasSeguidas = 4;
    private int impactoSequenciaDerrotas = -5;
    private int diferencaGoleada = 4;
    private int impactoGoleada = -3;
    /** Posicao relativa de forca (0 a 1) abaixo da qual o clube entra em cada faixa de meta. */
    private double percentilTitulo = 0.10;
    private double percentilAlto = 0.30;
    private double percentilMedio = 0.60;
    /** Alvo de cada faixa de percentil, da mais forte para a mais fraca (4 itens). */
    private List<AlvoMeta> alvosPontosCorridos =
            List.of(AlvoMeta.TITULO, AlvoMeta.TOP_4, AlvoMeta.MEIO_TABELA, AlvoMeta.EVITAR_ZONA_BAIXA);
    private List<AlvoMeta> alvosMataMata =
            List.of(AlvoMeta.TITULO, AlvoMeta.SEMIFINAL, AlvoMeta.QUARTAS, AlvoMeta.PRIMEIRA_FASE);
    private int topPontosCorridos = 4;
    private double fracaoMeioTabela = 0.5;
    private double fracaoZonaBaixa = 0.25;
    /** Impacto base de uma meta, multiplicado pelo peso da abrangencia do campeonato. */
    private int impactoMetaCumprida = 3;
    private int impactoMetaFalhou = -3;
    /** Evolucao exigida na forca media do elenco na meta geral de elenco. */
    private double evolucaoElenco = 2.0;
    /** Parte do valor do elenco que serve de arrecadacao de referencia na primeira temporada. */
    private double fatorArrecadacaoBase = 0.10;
    private int impactoMetaGeralCumprida = 5;
    private int impactoMetaGeralFalhou = -5;
    /** Maximo de clubes oferecidos ao tecnico demitido. */
    private int maxOpcoesClube = 5;

    public int getConfiancaInicial() { return confiancaInicial; }
    public void setConfiancaInicial(int v) { this.confiancaInicial = v; }
    public int getLimiteAviso() { return limiteAviso; }
    public void setLimiteAviso(int v) { this.limiteAviso = v; }
    public int getLimiteUltimato() { return limiteUltimato; }
    public void setLimiteUltimato(int v) { this.limiteUltimato = v; }
    public int getPisoCarencia() { return pisoCarencia; }
    public void setPisoCarencia(int v) { this.pisoCarencia = v; }
    public int getCarenciaJogos() { return carenciaJogos; }
    public void setCarenciaJogos(int v) { this.carenciaJogos = v; }
    public int getImpactoDividaAlto() { return impactoDividaAlto; }
    public void setImpactoDividaAlto(int v) { this.impactoDividaAlto = v; }
    public int getImpactoDividaCritico() { return impactoDividaCritico; }
    public void setImpactoDividaCritico(int v) { this.impactoDividaCritico = v; }
    public int getDerrotasSeguidas() { return derrotasSeguidas; }
    public void setDerrotasSeguidas(int v) { this.derrotasSeguidas = v; }
    public int getImpactoSequenciaDerrotas() { return impactoSequenciaDerrotas; }
    public void setImpactoSequenciaDerrotas(int v) { this.impactoSequenciaDerrotas = v; }
    public int getDiferencaGoleada() { return diferencaGoleada; }
    public void setDiferencaGoleada(int v) { this.diferencaGoleada = v; }
    public double getPercentilTitulo() { return percentilTitulo; }
    public void setPercentilTitulo(double v) { this.percentilTitulo = v; }
    public double getPercentilAlto() { return percentilAlto; }
    public void setPercentilAlto(double v) { this.percentilAlto = v; }
    public double getPercentilMedio() { return percentilMedio; }
    public void setPercentilMedio(double v) { this.percentilMedio = v; }
    public List<AlvoMeta> getAlvosPontosCorridos() { return alvosPontosCorridos; }
    public void setAlvosPontosCorridos(List<AlvoMeta> v) {
        this.alvosPontosCorridos = validar(v, List.of(AlvoMeta.TITULO, AlvoMeta.TOP_4, AlvoMeta.MEIO_TABELA,
                AlvoMeta.EVITAR_ZONA_BAIXA), "alvos-pontos-corridos");
    }
    public List<AlvoMeta> getAlvosMataMata() { return alvosMataMata; }
    public void setAlvosMataMata(List<AlvoMeta> v) {
        this.alvosMataMata = validar(v, List.of(AlvoMeta.TITULO, AlvoMeta.SEMIFINAL, AlvoMeta.QUARTAS,
                AlvoMeta.PRIMEIRA_FASE), "alvos-mata-mata");
    }

    private static List<AlvoMeta> validar(List<AlvoMeta> alvos, List<AlvoMeta> permitidos, String propriedade) {
        if (alvos == null || alvos.size() != 4 || !permitidos.containsAll(alvos)) {
            throw new IllegalArgumentException("futmaneger.diretoria." + propriedade
                    + " exige 4 alvos entre " + permitidos);
        }
        return List.copyOf(alvos);
    }

    public int getTopPontosCorridos() { return topPontosCorridos; }
    public void setTopPontosCorridos(int v) { this.topPontosCorridos = v; }
    public double getFracaoMeioTabela() { return fracaoMeioTabela; }
    public void setFracaoMeioTabela(double v) { this.fracaoMeioTabela = v; }
    public double getFracaoZonaBaixa() { return fracaoZonaBaixa; }
    public void setFracaoZonaBaixa(double v) { this.fracaoZonaBaixa = v; }
    public int getImpactoMetaCumprida() { return impactoMetaCumprida; }
    public void setImpactoMetaCumprida(int v) { this.impactoMetaCumprida = v; }
    public int getImpactoMetaFalhou() { return impactoMetaFalhou; }
    public void setImpactoMetaFalhou(int v) { this.impactoMetaFalhou = v; }
    public double getEvolucaoElenco() { return evolucaoElenco; }
    public void setEvolucaoElenco(double v) { this.evolucaoElenco = v; }
    public double getFatorArrecadacaoBase() { return fatorArrecadacaoBase; }
    public void setFatorArrecadacaoBase(double v) { this.fatorArrecadacaoBase = v; }
    public int getImpactoMetaGeralCumprida() { return impactoMetaGeralCumprida; }
    public void setImpactoMetaGeralCumprida(int v) { this.impactoMetaGeralCumprida = v; }
    public int getImpactoMetaGeralFalhou() { return impactoMetaGeralFalhou; }
    public void setImpactoMetaGeralFalhou(int v) { this.impactoMetaGeralFalhou = v; }
    public int getMaxOpcoesClube() { return maxOpcoesClube; }
    public void setMaxOpcoesClube(int v) { this.maxOpcoesClube = v; }
    public int getImpactoGoleada() { return impactoGoleada; }
    public void setImpactoGoleada(int v) { this.impactoGoleada = v; }
}