package com.futmaneger.infrastructure.config;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "futmaneger.motor")
public class MotorPartidaProperties {

    /** Gols esperados por time numa partida entre times de mesma força, sem mando. */
    private double golsBasePorTime = 1.25;
    /** Sensibilidade dos gols esperados à diferença de força (expoente por ponto de força). */
    private double sensibilidadeForca = 0.045;
    /** Pontos de força somados ao mandante e subtraídos do visitante. */
    private double bonusMando = 2.5;
    /** Pontos de força extras de um jogador diferenciado. */
    private double bonusDiferenciado = 3;
    /** Pontos de força extras de um jogador identificado com o clube. */
    private double bonusIdentificacao = 1;
    /** Pontos de força extras da identificação quando o time joga em casa. */
    private double bonusIdentificacaoEmCasa = 1;
    private double minimoGolsEsperados = 0.2;
    private double maximoGolsEsperados = 4.0;

    @PostConstruct
    void validar() {
        if (golsBasePorTime <= 0 || sensibilidadeForca < 0 || bonusMando < 0
                || bonusDiferenciado < 0 || bonusIdentificacao < 0 || bonusIdentificacaoEmCasa < 0) {
            throw new IllegalStateException("futmaneger.motor: valores devem ser positivos (gols-base-por-time > 0) e bônus não negativos");
        }
        if (minimoGolsEsperados <= 0 || minimoGolsEsperados > maximoGolsEsperados) {
            throw new IllegalStateException("futmaneger.motor: minimo-gols-esperados deve ser > 0 e <= maximo-gols-esperados");
        }
    }

    public double getGolsBasePorTime() { return golsBasePorTime; }
    public void setGolsBasePorTime(double v) { this.golsBasePorTime = v; }
    public double getSensibilidadeForca() { return sensibilidadeForca; }
    public void setSensibilidadeForca(double v) { this.sensibilidadeForca = v; }
    public double getBonusMando() { return bonusMando; }
    public void setBonusMando(double v) { this.bonusMando = v; }
    public double getBonusDiferenciado() { return bonusDiferenciado; }
    public void setBonusDiferenciado(double v) { this.bonusDiferenciado = v; }
    public double getBonusIdentificacao() { return bonusIdentificacao; }
    public void setBonusIdentificacao(double v) { this.bonusIdentificacao = v; }
    public double getBonusIdentificacaoEmCasa() { return bonusIdentificacaoEmCasa; }
    public void setBonusIdentificacaoEmCasa(double v) { this.bonusIdentificacaoEmCasa = v; }
    public double getMinimoGolsEsperados() { return minimoGolsEsperados; }
    public void setMinimoGolsEsperados(double v) { this.minimoGolsEsperados = v; }
    public double getMaximoGolsEsperados() { return maximoGolsEsperados; }
    public void setMaximoGolsEsperados(double v) { this.maximoGolsEsperados = v; }
}
