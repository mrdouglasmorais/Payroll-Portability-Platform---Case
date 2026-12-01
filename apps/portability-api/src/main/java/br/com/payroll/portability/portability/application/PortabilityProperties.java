package br.com.payroll.portability.portability.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.portability")
public class PortabilityProperties {

    /** Credor cessionário fixo da plataforma (não vem do formulário). */
    private String assigneeCreditor;

    /**
     * Dias de antecedência exigidos antes da data de desconto (D-x). Valor 0 permite operação no
     * próprio dia do desconto; 1 exige pelo menos o dia anterior (D-1).
     */
    private int cutoffDaysBeforeDiscount = 1;

    public String getAssigneeCreditor() {
        return assigneeCreditor;
    }

    public void setAssigneeCreditor(String assigneeCreditor) {
        this.assigneeCreditor = assigneeCreditor;
    }

    public int getCutoffDaysBeforeDiscount() {
        return cutoffDaysBeforeDiscount;
    }

    public void setCutoffDaysBeforeDiscount(int cutoffDaysBeforeDiscount) {
        this.cutoffDaysBeforeDiscount = cutoffDaysBeforeDiscount;
    }
}
