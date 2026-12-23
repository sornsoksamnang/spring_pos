package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.NewProductDTO;
import com.samang.pos.pos_system.dto.shop.ShopFilter;
import com.samang.pos.pos_system.dto.ProductImportDTO;
import com.samang.pos.pos_system.dto.ProductListDTO;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;
import com.samang.pos.pos_system.dto.StockAdjustmentDTO;
import com.samang.pos.pos_system.dto.StockMovementDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Color;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.entity.MovementType;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.exception.ApiException;
import com.samang.pos.pos_system.repository.StockMovementRepository;
import org.springframework.http.HttpStatus;
import com.samang.pos.pos_system.entity.ProductImportHistory;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.mapper.ProductMapper;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.repository.ColorRepository;
import com.samang.pos.pos_system.repository.ModelRepository;
import com.samang.pos.pos_system.repository.ProductImportHistoryRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@RequiredArgsConstructor
@Service
public class ProductServiceImpl implements ProductService {
    private final ProductRepository productRepository;
    private final ProductImportHistoryRepository productImportHistoryRepository;
    private final ProductMapper productMapper;
    private final StockMovementRepository stockMovementRepository;
    private final StockLedger stockLedger;
    private final BrandRepository brandRepository;
    private final ModelRepository modelRepository;
    private final ColorRepository colorRepository;

    @Override
    @Transactional
    public Product createProduct(Product product) {
        product.setBarcode(checkBarcode(product.getBarcode(), null));
        String name = "%s %s"
                .formatted(product.getModel().getName(), product.getColor().getName());
        product.setName(name);
        return productRepository.save(product);
    }

    @Override
    @Transactional
    public ProductListDTO create(NewProductDTO request, AppUser user) {
        Model model = resolveModel(request);
        Color color = resolveColor(request);
        String typed = request.name() == null ? "" : request.name().trim().replaceAll("\\s+", " ");
        String name = typed.isEmpty() ? "%s %s".formatted(model.getName(), color.getName()) : typed;
        if ((model.getId() != null && color.getId() != null && productRepository.existsByModelIdAndColorId(model.getId(), color.getId()))
                || productRepository.existsByNameIgnoreCase(name)) {
            throw new BadRequestException("%s is already in your products".formatted(name));
        }
        int openingStock = request.openingStock() == null ? 0 : request.openingStock();
        if (request.unitCost() != null && openingStock == 0) {
            throw new BadRequestException("Enter the opening stock that the cost is for, or leave the cost empty");
        }

        if (model.getBrand().getId() == null) {
            brandRepository.save(model.getBrand());
        }
        if (model.getId() == null) {
            model = modelRepository.save(model);
        }
        if (color.getId() == null) {
            color = colorRepository.save(color);
        }

        Product product = new Product();
        product.setModel(model);
        product.setColor(color);
        product.setName(name);
        product.setAvailableUnit(0);
        product.setSalePrice(request.salePrice());
        String image = request.imagePath() == null ? "" : request.imagePath().trim();
        if (!image.isEmpty() && !image.matches("(?i)(https?://|/)\\S+")) {
            throw new BadRequestException("The photo must be a web link starting with https://");
        }
        product.setImagePath(image.isEmpty() ? null : image);
        product.setBarcode(checkBarcode(request.barcode(), null));
        product = productRepository.save(product);

        if (openingStock > 0) {
            ProductImportDTO opening = new ProductImportDTO();
            opening.setProductId(product.getId());
            opening.setImportUnit(openingStock);
            opening.setImportPrice(request.unitCost());
            importProduct(opening, user);
        }
        return ProductListDTO.from(product);
    }

    private Model resolveModel(NewProductDTO request) {
        if (request.modelId() != null) {
            return modelRepository.findById(request.modelId())
                    .orElseThrow(() -> new ResponeNotFoundException("Model", request.modelId()));
        }
        String modelName = clean(request.modelName());
        if (modelName == null) {
            throw new BadRequestException("Choose a model or type a new model name");
        }
        Brand brand;
        if (request.brandId() != null) {
            brand = brandRepository.findById(request.brandId())
                    .orElseThrow(() -> new ResponeNotFoundException("Brand", request.brandId()));
        } else {
            String brandName = clean(request.brandName());
            if (brandName == null) {
                throw new BadRequestException("Choose a brand or type a new brand name");
            }
            brand = brandRepository.findFirstByNameIgnoreCase(brandName).orElseGet(() -> {
                Brand created = new Brand();
                created.setName(brandName);
                return created;
            });
        }
        if (brand.getId() != null) {
            var existing = modelRepository.findFirstByBrandIdAndNameIgnoreCase(brand.getId(), modelName);
            if (existing.isPresent()) {
                return existing.get();
            }
        }
        Model model = new Model();
        model.setName(modelName);
        model.setBrand(brand);
        return model;
    }

    private Color resolveColor(NewProductDTO request) {
        if (request.colorId() != null) {
            return colorRepository.findById(request.colorId())
                    .orElseThrow(() -> new ResponeNotFoundException("Color", request.colorId()));
        }
        String colorName = clean(request.colorName());
        if (colorName == null) {
            throw new BadRequestException("Choose a colour or type a new colour name");
        }
        return colorRepository.findFirstByNameIgnoreCase(colorName).orElseGet(() -> {
            Color created = new Color();
            created.setName(colorName);
            return created;
        });
    }

    /** Trims and squeezes spaces; null when nothing is left. */
    private static String clean(String text) {
        if (text == null) {
            return null;
        }
        String squeezed = text.trim().replaceAll("\\s+", " ");
        return squeezed.isEmpty() ? null : squeezed;
    }

    @Override
    public Product getById(Long id) {
        return productRepository.findById(id).
                orElseThrow(() -> new ResponeNotFoundException("Product",id));
    }

    @Override
    @Transactional
    public ProductImportHistory importProduct(ProductImportDTO productImportDTO, AppUser user) {
        if (productImportDTO.getProductId() == null) {
            throw new BadRequestException("Product id can not be null");
        }
        if (productImportDTO.getImportUnit() == null) {
            throw new BadRequestException("Import unit can not be null");
        }
        //save product
        //get and reuse product
        Product product = getById(productImportDTO.getProductId());
        Integer availableUnit = (product.getAvailableUnit() != null ? product.getAvailableUnit() : 0)
                + productImportDTO.getImportUnit();
        product.setAvailableUnit(availableUnit);
        productRepository.save(product);
        //save product history
        ProductImportHistory productImportHistory = productMapper.productImportHistory(productImportDTO, product);
        ProductImportHistory saved = productImportHistoryRepository.save(productImportHistory);
        stockLedger.record(product, MovementType.RECEIVED, productImportDTO.getImportUnit(), user,
                productImportDTO.getImportPrice() == null ? null : "Cost " + productImportDTO.getImportPrice().toPlainString() + " each",
                saved.getId());
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public ProductListDTO findByBarcode(String barcode) {
        String code = barcode == null ? "" : barcode.trim();
        return productRepository.findByBarcode(code).map(ProductListDTO::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No product has the barcode %s".formatted(code)));
    }

    @Override
    @Transactional
    public ProductListDTO setBarcode(Long productId, String barcode) {
        Product product = getById(productId);
        product.setBarcode(checkBarcode(barcode, productId));
        return ProductListDTO.from(productRepository.save(product));
    }

    /** Trims the code; blank means none. Rejects one that another product already has. */
    private String checkBarcode(String barcode, Long productId) {
        if (barcode == null || barcode.isBlank()) {
            return null;
        }
        String code = barcode.trim();
        productRepository.findByBarcode(code)
                .filter(other -> !other.getId().equals(productId))
                .ifPresent(other -> {
                    throw new BadRequestException("Barcode %s is already on %s".formatted(code, other.getName()));
                });
        return code;
    }

    @Override
    @Transactional
    public StockMovementDTO adjustStock(Long productId, StockAdjustmentDTO dto, AppUser user) {
        if (dto.quantity() == 0) {
            throw new BadRequestException("Quantity can not be 0");
        }
        Product product = productRepository.findAllByIdForUpdate(List.of(productId)).stream().findFirst()
                .orElseThrow(() -> new ResponeNotFoundException("Product", productId));
        int stock = product.getAvailableUnit() == null ? 0 : product.getAvailableUnit();
        if (stock + dto.quantity() < 0) {
            throw new BadRequestException("Only %d of %s in stock, so you can't take away %d"
                    .formatted(stock, product.getName(), -dto.quantity()));
        }
        product.setAvailableUnit(stock + dto.quantity());
        productRepository.save(product);
        return StockLedger.toDTO(stockLedger.record(product, MovementType.ADJUSTED, dto.quantity(), user, dto.reason().trim(), null));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StockMovementDTO> movements(Long productId, Pageable pageable) {
        getById(productId);
        return stockMovementRepository.findByProductIdOrderByCreatedAtDescIdDesc(productId, pageable).map(StockLedger::toDTO);
    }

    @Override
    public void setSalePrice(Long productId, BigDecimal price) {
        Product product = getById(productId);
        product.setSalePrice(price);
        productRepository.save(product);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductListDTO> search(String query, boolean inStockOnly, Pageable pageable) {
        return find(query, inStockOnly, false, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductListDTO> searchForShop(String query, Pageable pageable) {
        return find(query, false, true, pageable);
    }

    @Override
    public Page<ProductListDTO> searchForShop(ShopFilter filter, Pageable pageable) {
        Specification<Product> spec = matching(filter.q(), filter.inStock(), true).and((root, q, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (filter.brand() != null && !filter.brand().isBlank()) {
                where.add(cb.equal(cb.lower(root.join("model").join("brand").get("name")), filter.brand().trim().toLowerCase()));
            }
            if (filter.color() != null && !filter.color().isBlank()) {
                where.add(cb.equal(cb.lower(root.join("color").get("name")), filter.color().trim().toLowerCase()));
            }
            if (filter.minPrice() != null) {
                where.add(cb.greaterThanOrEqualTo(root.get("salePrice"), filter.minPrice()));
            }
            if (filter.maxPrice() != null) {
                where.add(cb.lessThanOrEqualTo(root.get("salePrice"), filter.maxPrice()));
            }
            return cb.and(where.toArray(Predicate[]::new));
        });
        Sort sort = switch (filter.sort() == null ? "" : filter.sort()) {
            case "price_asc" -> Sort.by("salePrice").ascending().and(Sort.by("name"));
            case "price_desc" -> Sort.by("salePrice").descending().and(Sort.by("name"));
            case "newest" -> Sort.by("id").descending();
            default -> Sort.by("name");
        };
        return productRepository.findAll(spec, PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort))
                .map(ProductListDTO::from);
    }

    @Override
    public List<ProductListDTO> shopVariants(Long productId) {
        Product product = getById(productId);
        if (product.getModel() == null) {
            return List.of(ProductListDTO.from(product));
        }
        return productRepository.findByModelId(product.getModel().getId()).stream()
                .filter(p -> p.getSalePrice() != null)
                .sorted(java.util.Comparator.comparing(p -> p.getColor() == null ? "" : p.getColor().getName()))
                .map(ProductListDTO::from)
                .toList();
    }

    private Page<ProductListDTO> find(String query, boolean inStockOnly, boolean pricedOnly, Pageable pageable) {
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by("name"));
        return productRepository.findAll(matching(query, inStockOnly, pricedOnly), sorted).map(ProductListDTO::from);
    }

    private static Specification<Product> matching(String query, boolean inStockOnly, boolean pricedOnly) {
        return (root, q, cb) -> {
            List<Predicate> where = new ArrayList<>();
            List<Predicate> words = new ArrayList<>();
            if (query != null && !query.isBlank()) {
                var model = root.join("model", JoinType.LEFT);
                var brand = model.join("brand", JoinType.LEFT);
                var color = root.join("color", JoinType.LEFT);
                for (String word : query.trim().toLowerCase().split("\\s+")) {
                    String like = "%" + word.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                    words.add(cb.or(
                            cb.like(cb.lower(root.get("name")), like, '\\'),
                            cb.like(cb.lower(brand.get("name")), like, '\\'),
                            cb.like(cb.lower(model.get("name")), like, '\\'),
                            cb.like(cb.lower(color.get("name")), like, '\\')));
                }
                // A scanned or typed barcode finds its product even though it matches no name.
                where.add(cb.or(cb.and(words.toArray(Predicate[]::new)), cb.equal(root.get("barcode"), query.trim())));
            }
            if (inStockOnly) {
                where.add(cb.greaterThan(root.get("availableUnit"), 0));
            }
            if (pricedOnly) {
                where.add(cb.isNotNull(root.get("salePrice")));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }
}
