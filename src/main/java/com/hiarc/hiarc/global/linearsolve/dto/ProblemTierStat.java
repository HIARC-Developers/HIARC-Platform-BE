package com.hiarc.hiarc.global.linearsolve.dto;

/** 티어별 풀이 수. 명세서 §4.2 — 이 맥락의 {@code tier} 에는 {@code level}·{@code label} 만 담기고 {@code rating} 은 없다. */
public record ProblemTierStat(PartnerTierDto tier, Integer solved) {}
